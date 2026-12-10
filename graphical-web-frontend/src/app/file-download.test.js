import { describe, expect, it, vi } from 'vitest';
import { exactSubmoduleReadHref, fileDownloadTemplate, fileRawTemplate, selectedSourceArchive, sourceArchiveTemplate,
  submoduleBrowseTemplate } from './file-download.js';
import { createHalClient } from './hal-client.js';

const repositoryId = '70cdfde7-467e-4bf2-ae8f-0b7fff4ca34a';
const path = '/api/repositories/' + repositoryId + '/file-download';
const template = path + '{?commitId,path}';
const rel = 'urn:magrathea-git:rel:file-download';
const commitId = 'a'.repeat(40);

it('accepts a submodule link only for the exact origin, repository, commit and path', () => {
  const origin = 'https://forge.test';
  const endpoint = `/api/repositories/${repositoryId}/submodule`;
  const selected = 'deps/a ü';
  const href = origin + endpoint + '?commitId=' + commitId + '&path=' + encodeURIComponent(selected);
  const repository = { repositoryId, _links: { 'urn:magrathea-git:rel:submodule': {
    href: endpoint + '{?commitId,path}', templated: true,
  } } };
  expect(submoduleBrowseTemplate(repository, origin)).toBe(endpoint + '{?commitId,path}');
  expect(exactSubmoduleReadHref(href, repositoryId, commitId, selected, origin)).toBe(href);
  for (const wrong of [href.replace(origin, 'https://foreign.test'), href.replace('/submodule?', '/file?'),
    href.replace(commitId, 'b'.repeat(40)), href + '&path=other', href.replace(repositoryId, 'other')]) {
    expect(exactSubmoduleReadHref(wrong, repositoryId, commitId, selected, origin)).toBeNull();
  }
});

describe('pinned file download', () => {
  it('only displays an exact repository template advertised by the current origin', () => {
    const advertised = href => ({ repositoryId, _links: { [rel]: { href, templated: true } } });
    expect(fileDownloadTemplate(advertised('https://forge.test' + template), 'https://forge.test')).toBe(template);
    for (const href of [null, path, template + '#x', 'https://other.test' + template, template.replace(repositoryId, 'other')]) {
      expect(fileDownloadTemplate(advertised(href), 'https://forge.test')).toBeNull();
    }
    expect(fileDownloadTemplate({ repositoryId }, 'https://forge.test')).toBeNull();
  });

  it('uses the caller transport and publishes only a complete binary attachment', async () => {
    const headers = { 'Content-Type': 'application/octet-stream', 'Content-Length': '3',
      'Content-Disposition': "attachment; filename*=UTF-8''caf%C3%A9.bin" };
    const request = vi.fn(async () => new Response(Uint8Array.of(0, 255, 2), { headers }));
    const client = createHalClient({ request });
    const read = () => client.fetchFileDownload(template, { commitId, path: 'dir/a +#' });
    const file = await read();
    expect(file.name).toBe('café.bin');
    expect([...new Uint8Array(await file.blob.arrayBuffer())]).toEqual([0, 255, 2]);
    expect(request.mock.calls[0][0]).toBe(path + '?commitId=' + commitId + '&path=dir%2Fa%20%2B%23');
    expect(request.mock.calls[0][1].redirect).toBe('error');
    for (const invalid of [{ 'Content-Type': 'text/html' }, { 'Content-Length': '1' },
      { 'Content-Disposition': "inline; filename*=UTF-8''x" }, { 'Content-Disposition': "attachment; filename*=UTF-8''..%2Fx" }]) {
      request.mockResolvedValueOnce(new Response(Uint8Array.of(0, 255, 2), { headers: { ...headers, ...invalid } }));
      await expect(read()).rejects.toThrow();
    }
  });

  it('probes metadata and hands the original URL to the native development download', async () => {
    const headers = { 'Content-Type': 'application/octet-stream', 'Content-Length': String(32 * 1024 * 1024),
      'Content-Disposition': "attachment; filename*=UTF-8''source.bin", 'Accept-Ranges': 'bytes' };
    const request = vi.fn(async () => new Response(null, { headers }));
    const client = createHalClient({ request });
    const url = path + '?commitId=' + commitId + '&path=dir%2Fa%20%2B%23';
    const probe = () => client.fetchFileDownload(template, { commitId, path: 'dir/a +#' }, { native: true });
    await expect(probe()).resolves.toEqual({ name: 'source.bin', href: url });
    expect(request).toHaveBeenCalledWith(url, { method: 'HEAD', cache: 'no-store', redirect: 'error',
      headers: { Accept: 'application/octet-stream' } });
    request.mockResolvedValueOnce(new Response(null, { status: 206, headers }));
    await expect(probe()).rejects.toMatchObject({ status: 206 });
  });

  it('admits only matching, canonical problem metadata on a failed HEAD', async () => {
    const reference = 'urn:uuid:06afde7e-034f-42bc-8afb-1cc2979dc40a';
    const internal = 'urn:magrathea-git:problem:internal-error';
    const storage = 'urn:magrathea-git:problem:storage-unavailable';
    const request = vi.fn();
    const client = createHalClient({ request });
    const probe = () => client.fetchFileDownload(template, { commitId, path: 'example.bin' }, { native: true });
    const response = (status, type, instance = reference, mediaType = 'application/problem+json') => new Response(null, {
      status, headers: { 'Content-Type': mediaType, 'Magrathea-Problem-Type': type, 'Magrathea-Problem-Instance': instance },
    });

    request.mockResolvedValueOnce(response(500, internal));
    await expect(probe()).rejects.toMatchObject({ status: 500, problemType: internal, problemInstance: reference });
    request.mockResolvedValueOnce(response(503, storage));
    const unavailable = probe();
    await expect(unavailable).rejects.toMatchObject({ status: 503, problemType: storage });
    await expect(unavailable).rejects.not.toHaveProperty('problemInstance');
    for (const malformed of [response(403, internal), response(500, storage), response(500, internal, reference + ', ' + reference),
      response(500, internal, reference.toUpperCase()), response(500, internal, reference, 'text/html')]) {
      request.mockResolvedValueOnce(malformed);
      const failure = probe();
      await expect(failure).rejects.toMatchObject({ status: malformed.status, problemType: null });
      await expect(failure).rejects.not.toHaveProperty('problemInstance');
    }
    expect(request.mock.calls.every(([, init]) => init.method === 'HEAD')).toBe(true);
  });
});

describe('authorized raw text', () => {
  const raw = '/api/repositories/' + repositoryId + '/file-raw';
  const rawTemplate = raw + '{?commitId,path}';
  it('accepts the exact raw relation and rejects other origins and resource paths', () => {
    const origin = 'https://forge.test';
    const advertised = href => ({ repositoryId, _links: { 'urn:magrathea-git:rel:file-raw': { href, templated: true } } });
    expect(fileRawTemplate(advertised(origin + rawTemplate), origin)).toBe(rawTemplate);
    expect(fileRawTemplate(advertised('https://other.test' + rawTemplate), origin)).toBeNull();
    expect(fileRawTemplate(advertised(origin + template), origin)).toBeNull();
  });

  it('uses the caller transport and rejects altered or incomplete text', async () => {
    const body = new TextEncoder().encode('<b>café</b>');
    const headers = { 'Content-Type': 'text/plain; charset=UTF-8', 'Content-Disposition': 'inline', 'Content-Length': String(body.length) };
    const request = vi.fn(async () => new Response(body, { headers }));
    const client = createHalClient({ request });
    const read = () => client.fetchRawFile(rawTemplate, commitId, 'dir/a +#');
    await expect(read()).resolves.toBe('<b>café</b>');
    expect(request.mock.calls[0][0]).toBe(raw + '?commitId=' + commitId + '&path=dir%2Fa%20%2B%23');
    expect(request.mock.calls[0][1]).toMatchObject({ cache: 'no-store', redirect: 'error', headers: { Accept: 'text/plain' } });
    for (const invalid of [{ 'Content-Type': 'text/html' }, { 'Content-Disposition': 'attachment' }, { 'Content-Length': '1' }]) {
      request.mockResolvedValueOnce(new Response(body, { headers: { ...headers, ...invalid } }));
      await expect(read()).rejects.toThrow();
    }
    request.mockResolvedValueOnce(new Response(Uint8Array.of(0xff), { headers: { ...headers, 'Content-Length': '1' } }));
    await expect(read()).rejects.toThrow();
  });
});

describe('pinned source archives', () => {
  const archivePath = '/api/repositories/' + repositoryId + '/source-archive';
  const archiveTemplate = archivePath + '{?commitId,path}';

  it('offers only an authorized attachment for the active tree identity', () => {
    const origin = 'https://forge.test';
    const rel = 'urn:magrathea-git:rel:source-archive';
    const repository = href => ({ repositoryId, _links: { [rel]: { templated: true, href } } });
    const sourceArchive = sourceArchiveTemplate(repository(origin + archiveTemplate), origin);
    expect(sourceArchive).toBe(archiveTemplate);
    expect(sourceArchiveTemplate(repository('https://other.test' + archiveTemplate), origin)).toBeNull();

    const route = { kind: 'repository-tree', repositoryId, commitId, pathSegments: ['docs'] };
    const representation = { repositoryId, commitId, treePath: 'docs' };
    const state = { code: { sourceArchive }, route, representation: { repositoryId }, tree: { representation } };
    expect(selectedSourceArchive(state)).toEqual({ template: archiveTemplate, commitId, path: 'docs' });
    expect(selectedSourceArchive({ ...state, route: { ...route, commitId: 'b'.repeat(40) } })).toBeNull();
    expect(selectedSourceArchive({ ...state, tree: { representation: { ...representation, treePath: '' } } })).toBeNull();
    expect(selectedSourceArchive({ ...state, tree: { representation, offline: true } })).toBeNull();
  });

  it('downloads ZIPs through the caller transport using the optional directory and archive-specific bound', async () => {
    const headers = { 'Content-Type': 'application/zip', 'Content-Length': '4',
      'Content-Disposition': "attachment; filename*=UTF-8''source.zip" };
    const body = Uint8Array.of(0x50, 0x4b, 3, 4);
    const request = vi.fn(async () => new Response(body, { headers }));
    const client = createHalClient({ request });
    await expect(client.fetchSourceArchive(archiveTemplate, { commitId, path: '' })).resolves.toMatchObject({ name: 'source.zip' });
    expect(request.mock.calls[0][0]).toBe(archivePath + '?commitId=' + commitId);
    await client.fetchSourceArchive(archiveTemplate, { commitId, path: 'docs/a +#' });
    expect(request.mock.calls[1][0]).toBe(archivePath + '?commitId=' + commitId + '&path=docs%2Fa%20%2B%23');
    const invalidHeaders = { ...headers, 'Content-Length': String(42 * 1024 * 1024 + 1) };
    request.mockResolvedValueOnce(new Response(body, { headers: invalidHeaders }));
    await expect(client.fetchSourceArchive(archiveTemplate, { commitId, path: '' })).rejects.toThrow('Invalid file attachment');
  });

  it('follows the independently advertised TAR.GZ template and checks the compressed response format', async () => {
    const origin = 'https://forge.test';
    const rel = 'urn:magrathea-git:rel:source-archive-tar-gz';
    const tarPath = archivePath + '-tar-gz';
    const tarTemplate = tarPath + '{?commitId,path}';
    const repository = href => ({ repositoryId, _links: { [rel]: { templated: true, href } } });
    expect(sourceArchiveTemplate(repository(origin + tarTemplate), origin, 'tar.gz')).toBe(tarTemplate);
    expect(sourceArchiveTemplate(repository(origin + archiveTemplate), origin, 'tar.gz')).toBeNull();

    const headers = { 'Content-Type': 'application/gzip', 'Content-Length': '3',
      'Content-Disposition': "attachment; filename*=UTF-8''source.tar.gz" };
    const bytes = Uint8Array.of(31, 139, 8);
    const request = vi.fn(async () => new Response(bytes, { headers }));
    const client = createHalClient({ request });
    const download = () => client.fetchSourceArchive(tarTemplate, { commitId, path: 'a #1' }, 'tar.gz');
    await expect(download()).resolves.toMatchObject({ name: 'source.tar.gz' });
    expect(request.mock.calls[0][0]).toBe(tarPath + '?commitId=' + commitId + '&path=a%20%231');
    expect(request.mock.calls[0][1]).toMatchObject({ headers: { Accept: 'application/gzip' } });
    request.mockResolvedValueOnce(new Response(bytes, { headers: { ...headers, 'Content-Type': 'application/zip' } }));
    await expect(download()).rejects.toThrow('Invalid file attachment');
  });

  it('passes the negotiated archive URL to the native download after a successful HEAD', async () => {
    const headers = { 'Content-Type': 'application/zip', 'Content-Length': '32', 'Accept-Ranges': 'bytes',
      'Content-Disposition': "attachment; filename*=UTF-8''source.zip" };
    const request = vi.fn(async () => new Response(null, { headers }));
    const client = createHalClient({ request });
    const href = archivePath + '?commitId=' + commitId;
    const head = () => client.fetchSourceArchive(archiveTemplate, { commitId }, 'zip', { native: true });
    await expect(head()).resolves.toEqual({ name: 'source.zip', href });
    expect(request.mock.calls[0]).toEqual([href, {
      method: 'HEAD', cache: 'no-store', redirect: 'error', headers: { Accept: 'application/zip' },
    }]);
    request.mockResolvedValueOnce(new Response(null, { headers: { ...headers, 'Accept-Ranges': 'none' } }));
    await expect(head()).rejects.toThrow('The attachment cannot be resumed');
  });
});
