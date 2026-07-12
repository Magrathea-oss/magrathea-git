import type { RouteObject } from 'react-router-dom';

import { GroupRouteBoundary } from '../features/groups/GroupRouteBoundary';
import { RepositoryLayout } from '../features/repositories/RepositoryLayout';
import {
  CodeBoundary,
  CommitsBoundary,
  PullRequestsBoundary,
  RepositoryOverviewBoundary,
} from '../features/repositories/RepositoryRouteBoundaries';
import type { PolicyCatalogPort } from '../features/repository-policy/ports';
import { RepositoryPolicyRoute } from '../features/repository-policy/RepositoryPolicyRoute';
import { AppShell } from './AppShell';
import { HomeBoundary, RouteErrorBoundary } from './ScaffoldPages';

export interface FrontendDependencies {
  readonly policyCatalog?: PolicyCatalogPort;
}

export function createRoutes(
  dependencies: FrontendDependencies = {},
): RouteObject[] {
  return [
    {
      path: '/',
      element: <AppShell />,
      errorElement: <RouteErrorBoundary />,
      children: [
        { index: true, element: <HomeBoundary /> },
        { path: 'groups/*', element: <GroupRouteBoundary /> },
        {
          path: 'repositories/:repositoryId',
          element: <RepositoryLayout />,
          children: [
            { index: true, element: <RepositoryOverviewBoundary /> },
            { path: 'code', element: <CodeBoundary /> },
            { path: 'commits', element: <CommitsBoundary /> },
            { path: 'pull-requests', element: <PullRequestsBoundary /> },
            {
              path: 'pull-requests/:pullRequestId',
              element: <PullRequestsBoundary />,
            },
            {
              path: 'policy',
              element: (
                <RepositoryPolicyRoute
                  catalogPort={dependencies.policyCatalog}
                />
              ),
            },
          ],
        },
      ],
    },
  ];
}

export const routes = createRoutes();
