#!/bin/sh
set -eu

mkdir -p /app/uploads /app/uploads-cnh
chown -R arreda:arreda /app/uploads /app/uploads-cnh

exec su-exec arreda "$@"
