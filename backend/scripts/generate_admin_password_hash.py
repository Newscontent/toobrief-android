#!/usr/bin/env python3
"""Generate bcrypt hash for ADMIN_PASSWORD_HASH in backend/.env."""

import sys

import bcrypt


def main() -> None:
    password = sys.argv[1] if len(sys.argv) > 1 else input("Password: ")
    hashed = bcrypt.hashpw(password.encode("utf-8"), bcrypt.gensalt())
    print(hashed.decode("utf-8"))


if __name__ == "__main__":
    main()
