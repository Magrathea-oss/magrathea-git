#!/usr/bin/env bash
set -euo pipefail

usage() {
  echo 'Usage: bash scripts/dev-web.sh --acknowledge-single-operator [--ssh-public-key ABSOLUTE_PATH | --prepare-review-sample NEW_DIRECTORY | --enable-code-review REPOSITORY_UUID | --enable-review-merge REPOSITORY_UUID | --disable-review-merge REPOSITORY_UUID | --record-review-check REPOSITORY_UUID PR_ID SOURCE_COMMIT NAME STATUS]' >&2
  echo 'Starts the development web application on 127.0.0.1 without a login.' >&2
  echo 'With --ssh-public-key, enrolls the key before startup and enables Git SSH on 127.0.0.1.' >&2
  exit 2
}

publish_development_file() {
  local candidate=$1 destination=$2
  if ! ln -T -- "$candidate" "$destination" 2>/dev/null; then
    if [[ ! -f $destination || -L $destination ]]; then
      echo "Could not initialize the development file $destination" >&2
      return 1
    fi
  fi
}

write_development_installation_id() (
  local candidate
  candidate=$(mktemp -- "$MAGRATHEA_DEV_DATA_DIRECTORY/.installation-id.XXXXXXXX")
  trap 'rm -f -- "$candidate"' EXIT
  python3 -c 'import uuid; print(uuid.uuid4())' > "$candidate"
  publish_development_file "$candidate" "$dev_identity_file"
)

prepare_development_host_key() (
  if [[ -L $dev_host_key || ( -e $dev_host_key && ! -f $dev_host_key ) ]]; then
    echo 'The development SSH host key must be a regular file.' >&2
    return 1
  fi
  if [[ -f $dev_host_key ]]; then return; fi
  local staging
  staging=$(mktemp -d -- "$MAGRATHEA_DEV_DATA_DIRECTORY/.ssh-host.XXXXXXXX")
  trap 'rm -f -- "$staging/host" "$staging/host.pub"; rmdir -- "$staging"' EXIT
  ssh-keygen -q -t ed25519 -N '' -f "$staging/host"
  publish_development_file "$staging/host" "$dev_host_key"
)

[[ ${1:-} == --acknowledge-single-operator ]] || usage
shift
dev_ssh_public_key=
if [[ ${1:-} == --ssh-public-key ]]; then
  [[ $# -eq 2 && $2 == /* ]] || usage
  dev_ssh_public_key=$2
  dev_ssh_port=${MAGRATHEA_DEV_SSH_PORT:-2222}
  if [[ ! $dev_ssh_port =~ ^[1-9][0-9]{0,4}$ ]] || (( dev_ssh_port > 65535 )); then
    echo 'MAGRATHEA_DEV_SSH_PORT must be an integer from 1 to 65535.' >&2
    exit 2
  fi
  shift 2
fi
review_operation=
if (( $# > 0 )); then
  case "$1" in
    --prepare-review-sample) [[ $# -eq 2 && -n $2 ]] || usage ;;
    --enable-code-review|--enable-review-merge|--disable-review-merge) [[ $# -eq 2 ]] || usage ;;
    --record-review-check) [[ $# -eq 6 ]] || usage ;;
    *) usage ;;
  esac
  if [[ $1 == --prepare-review-sample ]]; then
    MAGRATHEA_DEV_DATA_DIRECTORY=$(python3 -c 'import os, sys; print(os.path.abspath(sys.argv[1]))' "$2")
  else
    [[ $2 =~ ^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$ ]] || usage
  fi
  review_operation=$1
fi

cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
dev_jar=bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar
if [[ ! -f $dev_jar ]]; then
  echo 'Build first: ./mvnw -pl bootstrap-application -am -DskipTests package' >&2
  exit 2
fi

umask 077
export MAGRATHEA_DEV_DATA_DIRECTORY="${MAGRATHEA_DEV_DATA_DIRECTORY:-$PWD/.magrathea-development}"
MAGRATHEA_DEV_DATA_DIRECTORY=$(python3 -c 'import os, sys; print(os.path.abspath(sys.argv[1]))' "$MAGRATHEA_DEV_DATA_DIRECTORY")
if [[ -L $MAGRATHEA_DEV_DATA_DIRECTORY ]]; then
  echo 'The development data directory must not be a symbolic link.' >&2
  exit 2
fi
case "$review_operation" in
  --prepare-review-sample)
    python3 scripts/prepare-review-sample.py "$dev_jar" "$MAGRATHEA_DEV_DATA_DIRECTORY" ;;
  --enable-code-review)
    java -jar "$dev_jar" review-access enable --data-dir "$MAGRATHEA_DEV_DATA_DIRECTORY" --repository "$2" ;;
  --enable-review-merge)
    java -jar "$dev_jar" review-access enable-merge --data-dir "$MAGRATHEA_DEV_DATA_DIRECTORY" --repository "$2" ;;
  --disable-review-merge)
    java -jar "$dev_jar" review-access disable-merge --data-dir "$MAGRATHEA_DEV_DATA_DIRECTORY" --repository "$2" ;;
  --record-review-check)
    java -jar "$dev_jar" review-check record --data-dir "$MAGRATHEA_DEV_DATA_DIRECTORY" --repository "$2" \
      --review "$3" --source "$4" --name "$5" --status "$6" ;;
esac
mkdir -p -- "$MAGRATHEA_DEV_DATA_DIRECTORY"
dev_identity_file="$MAGRATHEA_DEV_DATA_DIRECTORY/development-installation-id"
if [[ -L $dev_identity_file ]]; then
  echo 'The development installation identity must not be a symbolic link.' >&2
  exit 2
fi
if [[ ! -e $dev_identity_file ]]; then
  write_development_installation_id
fi
export MAGRATHEA_DEV_INSTALLATION_ID
MAGRATHEA_DEV_INSTALLATION_ID=$(cat -- "$dev_identity_file")

if [[ ! -e $MAGRATHEA_DEV_DATA_DIRECTORY/identity-access.sqlite ]]; then
  # A fresh random secret travels only through stdin and is never retained.
  # Switching this installation to LOCAL bearer later requires offline recovery.
  python3 -c 'import secrets; print(secrets.token_urlsafe(48))' |
    java -jar "$dev_jar" local-admin init \
      --data-dir "$MAGRATHEA_DEV_DATA_DIRECTORY" --username development.admin --secret-stdin
fi

dev_ssh_args=()
if [[ -n $dev_ssh_public_key ]]; then
  java -jar "$dev_jar" ssh-git enroll-local-key --data-dir "$MAGRATHEA_DEV_DATA_DIRECTORY" \
    --public-key-file "$dev_ssh_public_key"
  dev_host_key="$MAGRATHEA_DEV_DATA_DIRECTORY/ssh-host-ed25519"
  prepare_development_host_key
  dev_ssh_args=(
    --server.address=127.0.0.1
    --magrathea.ssh-git.enabled=true
    "--magrathea.ssh-git.data-directory=$MAGRATHEA_DEV_DATA_DIRECTORY"
    --magrathea.ssh-git.bind-host=127.0.0.1
    "--magrathea.ssh-git.bind-port=$dev_ssh_port"
    --magrathea.ssh-git.advertised-host=127.0.0.1
    "--magrathea.ssh-git.advertised-port=$dev_ssh_port"
    "--magrathea.ssh-git.host-key-path=$dev_host_key"
  )
  for dev_ssh_capacity in request upload-pack receive-pack; do
    dev_ssh_args+=("--magrathea.ssh-git.$dev_ssh_capacity.thread-cap=1" "--magrathea.ssh-git.$dev_ssh_capacity.queue-cap=16")
  done
  echo "Development Git SSH on 127.0.0.1:$dev_ssh_port"
fi
echo "Development web access: http://127.0.0.1:${MAGRATHEA_DEV_PORT:-8080}"
echo "Persistent development data: $MAGRATHEA_DEV_DATA_DIRECTORY"
exec java -jar "$dev_jar" --spring.profiles.active=development \
  --magrathea.open-access.single-operator-acknowledged=true "${dev_ssh_args[@]}"
