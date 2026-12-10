"""Build a private development installation and publish it without replacing another directory."""
import ctypes
import errno
import os
from pathlib import Path
import secrets
import subprocess
import sys
import tempfile


def publish(staging, destination):
    libc = ctypes.CDLL(None, use_errno=True)
    # Linux renameat2 with AT_FDCWD and RENAME_NOREPLACE also protects an empty destination.
    rename = libc.renameat2
    rename.argtypes = [ctypes.c_int, ctypes.c_char_p, ctypes.c_int, ctypes.c_char_p, ctypes.c_uint]
    if rename(-100, os.fsencode(staging), -100, os.fsencode(destination), 1) != 0:
        code = ctypes.get_errno()
        if code == errno.EEXIST:
            raise FileExistsError("The review sample needs a new data directory.")
        raise OSError(code, os.strerror(code))


def prepare(jar, destination):
    if os.path.lexists(destination):
        raise FileExistsError("The review sample needs a new data directory.")
    os.umask(0o077)
    with tempfile.TemporaryDirectory(prefix=".magrathea-review-", dir=destination.parent) as temporary:
        staging = Path(temporary) / "installation"
        staging.mkdir(mode=0o700)
        java = ["java", "-jar", jar]
        subprocess.run(java + ["local-admin", "init", "--data-dir", staging, "--username",
                               "development.admin", "--secret-stdin"],
                       input=secrets.token_urlsafe(48) + "\n", text=True, check=True)
        result = subprocess.run(java + ["review-sample", "prepare", "--data-dir", staging],
                                check=True, stdout=subprocess.PIPE, text=True)
        publish(staging, destination)
        print(result.stdout, end="")


if __name__ == "__main__":
    try:
        prepare(sys.argv[1], Path(sys.argv[2]))
    except (OSError, subprocess.CalledProcessError) as error:
        sys.exit(str(error))
