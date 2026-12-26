#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
command -v node >/dev/null || { echo "Node.js is missing on this server"; exit 1; }
command -v openssl >/dev/null || { echo "openssl is missing on this server"; exit 1; }
exec node publish.mjs "$@"
