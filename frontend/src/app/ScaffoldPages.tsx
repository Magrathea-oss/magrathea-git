import { isRouteErrorResponse, useRouteError } from 'react-router-dom';

import { BoundaryPage } from './BoundaryPage';

export function HomeBoundary() {
  return (
    <BoundaryPage
      eyebrow="Web experience"
      title="A clear path through your work"
    >
      <p>
        This frontend foundation defines navigation and layout boundaries only.
        Backend integration and product behavior are not implemented here.
      </p>
    </BoundaryPage>
  );
}

export function RouteErrorBoundary() {
  const error = useRouteError();
  const title = isRouteErrorResponse(error)
    ? `${error.status} ${error.statusText}`
    : 'Page unavailable';

  return (
    <BoundaryPage eyebrow="Navigation" title={title}>
      <p>The requested frontend route could not be displayed.</p>
    </BoundaryPage>
  );
}
