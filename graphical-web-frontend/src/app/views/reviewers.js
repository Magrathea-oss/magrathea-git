import { createErrorReference, createStatusPanel, createViewElement as el, ERROR_REFERENCE_GUIDANCE } from './shell-components.js';
import { repositoryReadIssue } from '../repository-read-problem.js';

function button(text, key, run) {
  const node = el('button', { text, attributes: { type: 'button', ['data-' + key]: '' } });
  node.addEventListener('click', run);
  return node;
}

function personLabel(person) {
  const label = el('span', { className: 'reviewer-label', text: person.subject ?? person.principal });
  if (person.issuer) label.append(el('small', { text: person.issuer }));
  return label;
}

function retryAlert(title, attribute, retry, reference) {
  const alert = createStatusPanel({
    tone: 'danger', role: 'alert', title,
    message: reference ? ERROR_REFERENCE_GUIDANCE : 'The review store is temporarily busy.',
    actionLabel: 'Try again', onAction: retry,
  });
  alert.setAttribute(attribute, '');
  return alert;
}

export function createReviewersPanel(router, href) {
  const panel = el('aside', { className: 'reviewers-panel', attributes: { 'aria-label': 'Reviewers' } });
  const assigned = el('div', { attributes: { 'data-reviewer-list-results': '', tabindex: '-1' } });
  const picker = el('details');
  const toggle = el('summary', { text: 'Request a reviewer', attributes: { 'data-find-reviewer': '' } });
  const form = el('form');
  const subject = el('input', { attributes: { name: 'reviewerSubject', required: '', maxlength: '1024', autocomplete: 'off' } });
  const issuer = el('input', { attributes: { name: 'reviewerIssuer', type: 'url', maxlength: '2048' } });
  const issuerLabel = el('label', { text: 'Identity provider URL' });
  issuerLabel.append(issuer);
  issuerLabel.hidden = true;
  const subjectLabel = el('label', { text: 'External subject or reviewer ID' });
  subjectLabel.append(subject);
  const search = el('button', { text: 'Find reviewer', attributes: { type: 'submit', 'data-search-reviewer': '' } });
  form.append(subjectLabel, issuerLabel, search);
  const matches = el('div', { attributes: { 'aria-live': 'polite', 'data-reviewer-search-results': '', tabindex: '-1' } });
  const status = el('p', { attributes: { role: 'status' } });
  picker.append(toggle, form, matches);
  panel.append(el('h3', { text: 'Reviewers' }), assigned, picker, status);
  let generation = 0;
  let listing = 0;

  function focusAfterRequest(container, trigger) {
    const document = panel.ownerDocument;
    const active = document.activeElement;
    const owned = container.contains(active) || (trigger && active === trigger);
    return target => {
      if (owned && (document.activeElement === document.body || document.activeElement === active)) target?.focus();
    };
  }

  async function change(person, requested, source) {
    source.disabled = true;
    try {
      await router.setReviewer(href, person.principal, requested);
      generation++;
      picker.open = false;
      matches.replaceChildren();
      subject.value = '';
      issuer.value = '';
      issuerLabel.hidden = true;
      await load(null);
      status.textContent = requested ? 'Review requested.' : 'Review request removed.';
      toggle.focus();
    } catch {
      status.textContent = 'Could not confirm the change. Reload the review to check current access.';
    } finally { source.disabled = false; }
  }

  async function load(after) {
    const current = ++listing;
    const restoreFocus = focusAfterRequest(assigned);
    assigned.replaceChildren(el('p', { text: 'Loading reviewers…', attributes: { role: 'status' } }));
    try {
      const page = await router.readReviewers(href, after ? { after } : {});
      if (current !== listing || !panel.isConnected) return;
      assigned.replaceChildren();
      if (!page.reviewers.length) assigned.append(el('p', { text: after ? 'No more reviewers' : 'No reviewers requested' }));
      for (const person of page.reviewers) {
        const row = el('div', { className: 'reviewer-row', attributes: { 'data-assigned-reviewer': person.principal } });
        const remove = button('Remove', 'remove-reviewer', event => change(person, false, event.currentTarget));
        remove.setAttribute('aria-label', 'Remove review request for ' + (person.subject ?? person.principal));
        row.append(personLabel(person), remove);
        assigned.append(row);
      }
      if (after) assigned.append(button('First reviewers', 'first-reviewers', () => load(null)));
      if (page.next) assigned.append(button('Next reviewers', 'next-reviewers', () => load(page.next)));
      restoreFocus(assigned);
    } catch (error) {
      if (current !== listing || !panel.isConnected) return;
      const reference = error?.problemInstance;
      if (reference || repositoryReadIssue(error) === 'review-read-unavailable') {
        const alert = retryAlert('Reviewers unavailable', 'data-reviewer-list-retry', () => load(after), reference);
        assigned.replaceChildren(alert);
        if (reference) assigned.append(createErrorReference(reference, 'data-reviewer-list-reference'));
        restoreFocus(alert.querySelector('button'));
      } else {
        assigned.replaceChildren(el('p', { text: 'Reviewers unavailable' }), button('Retry', 'retry-reviewers', () => load(after)));
      }
    }
  }

  async function find(query) {
    const current = ++generation;
    const restoreFocus = focusAfterRequest(matches, search);
    matches.replaceChildren();
    status.textContent = 'Searching…';
    try {
      const page = await router.readReviewers(href, query);
      if (current !== generation || !panel.isConnected) return;
      status.textContent = '';
      if (page.canNarrowByIssuer) {
        issuerLabel.hidden = false;
        status.textContent = 'Check the exact subject or narrow the search by identity provider.';
        issuer.focus();
      } else if (!page.matches.length) {
        matches.append(el('p', { text: 'No eligible reviewer matches this subject.' }));
      } else {
        for (const person of page.matches) {
          const row = el('div', { className: 'reviewer-row' });
          row.append(personLabel(person), person.requested ? el('small', { text: 'Requested' })
            : button('Request', 'request-reviewer', event => change(person, true, event.currentTarget)));
          matches.append(row);
        }
      }
      restoreFocus(matches);
    } catch (error) {
      if (current !== generation || !panel.isConnected) return;
      const reference = error?.problemInstance;
      if (reference || repositoryReadIssue(error) === 'review-read-unavailable') {
        status.textContent = '';
        const alert = retryAlert('Reviewer search unavailable', 'data-reviewer-search-retry', () => find(query), reference);
        matches.replaceChildren(alert);
        if (reference) matches.append(createErrorReference(reference, 'data-reviewer-search-reference'));
        restoreFocus(alert.querySelector('button'));
      } else {
        status.textContent = 'Reviewer search unavailable. Try again.';
      }
    }
  }

  form.addEventListener('submit', event => {
    event.preventDefault();
    const query = { subject: subject.value };
    if (!issuerLabel.hidden && issuer.value) query.issuer = issuer.value;
    void find(query);
  });
  subject.addEventListener('input', () => {
    generation++;
    matches.replaceChildren();
    status.textContent = '';
    issuerLabel.hidden = true;
    issuer.value = '';
  });
  issuer.addEventListener('input', () => { generation++; matches.replaceChildren(); status.textContent = ''; });
  void load(null);
  return panel;
}
