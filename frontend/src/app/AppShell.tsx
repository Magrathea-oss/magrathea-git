import { Link, NavLink, Outlet } from 'react-router-dom';

export function AppShell() {
  return (
    <div className="app-shell">
      <a className="skip-link" href="#main-content">
        Skip to main content
      </a>
      <header className="site-header">
        <Link className="brand" to="/" aria-label="Magrathea Git home">
          <span className="brand-mark" aria-hidden="true">
            M
          </span>
          <span>Magrathea Git</span>
        </Link>
        <nav className="global-nav" aria-label="Primary navigation">
          <NavLink to="/groups">Groups</NavLink>
        </nav>
      </header>
      <main id="main-content" tabIndex={-1}>
        <Outlet />
      </main>
      <footer className="site-footer">
        <span>Magrathea Git</span>
        <span>Independent frontend scaffold</span>
      </footer>
    </div>
  );
}
