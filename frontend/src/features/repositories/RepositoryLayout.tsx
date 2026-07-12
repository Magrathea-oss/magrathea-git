import { NavLink, Outlet, useParams } from 'react-router-dom';

export function RepositoryLayout() {
  const { repositoryId } = useParams();
  const repositoryLabel = repositoryId ?? 'Repository';

  return (
    <section className="repository-layout" aria-labelledby="repository-title">
      <header className="repository-header">
        <p className="eyebrow">Repository workspace</p>
        <h1 id="repository-title">{repositoryLabel}</h1>
        <nav className="repository-nav" aria-label="Repository navigation">
          <NavLink end to=".">
            Overview
          </NavLink>
          <NavLink to="code">Code</NavLink>
          <NavLink to="commits">Commits</NavLink>
          <NavLink to="pull-requests">Pull requests</NavLink>
          <NavLink to="policy">Policy</NavLink>
        </nav>
      </header>
      <div className="repository-content">
        <Outlet />
      </div>
    </section>
  );
}
