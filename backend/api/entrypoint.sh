#!/bin/sh
# Run additive Alembic migrations, then start the API.
set -eu
cd /app
if [ -f /app/alembic.ini ]; then
  echo "Running Alembic migrations..."
  alembic -c /app/alembic.ini upgrade head || {
    echo "WARNING: Alembic migrate failed; continuing (create_all/ensure_* still apply)."
  }
fi
exec "$@"
