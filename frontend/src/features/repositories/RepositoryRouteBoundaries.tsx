import { useParams } from 'react-router-dom';

interface RepositoryBoundaryProps {
  title: string;
  description: string;
}

function RepositoryBoundary({ title, description }: RepositoryBoundaryProps) {
  return (
    <section className="content-panel" aria-labelledby="section-title">
      <h2 id="section-title">{title}</h2>
      <p>{description}</p>
    </section>
  );
}

export function RepositoryOverviewBoundary() {
  return (
    <RepositoryBoundary
      title="Repository overview"
      description="Repository summary data requires a future browser adapter."
    />
  );
}

export function CodeBoundary() {
  return (
    <RepositoryBoundary
      title="Code"
      description="Tree and blob browsing are not connected in this scaffold."
    />
  );
}

export function CommitsBoundary() {
  return (
    <RepositoryBoundary
      title="Commits"
      description="Commit history is not connected in this scaffold."
    />
  );
}

export function PullRequestsBoundary() {
  const { pullRequestId } = useParams();

  return (
    <RepositoryBoundary
      title={
        pullRequestId === undefined
          ? 'Pull requests'
          : `Pull request ${pullRequestId}`
      }
      description="Pull request data and actions require a future browser adapter."
    />
  );
}
