#!/bin/bash
# Pushes the current branch to origin, then builds and deploys skills-chatbot
# to the existing, manually-created askChatbotFunction Lambda. This exists as
# a stand-in for CI/CD while GitHub Actions is account-restricted (see
# .github/workflows/deploy.yml, which does the same build/zip/update steps
# and can replace this script once Actions is unblocked).
#
# This script authenticates to AWS using environment variables ONLY. It never
# reads or writes ~/.aws/config or ~/.aws/credentials, so it won't touch any
# managed/corporate AWS CLI profile already configured on this machine.
#
# Usage:
#   ./deploy.sh [git-remote] [git-branch]
#
# Required environment (export these yourself, or put them in a local
# .env.deploy file — see .env.deploy.example — which this script will source
# if present; .env.deploy is gitignored and never committed):
#   AWS_ACCESS_KEY_ID
#   AWS_SECRET_ACCESS_KEY
#
# Optional environment overrides:
#   FUNCTION_NAME (default: askChatbotFunction)
#   AWS_REGION    (default: eu-west-2)

set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")"

if [ -f .env.deploy ]; then
  echo "==> Loading credentials from .env.deploy"
  set -a
  # shellcheck disable=SC1091
  source .env.deploy
  set +a
fi

REMOTE="${1:-origin}"
BRANCH="${2:-main}"
FUNCTION_NAME="${FUNCTION_NAME:-askChatbotFunction}"
AWS_REGION="${AWS_REGION:-eu-west-2}"
export AWS_REGION

if [ -z "${AWS_ACCESS_KEY_ID:-}" ] || [ -z "${AWS_SECRET_ACCESS_KEY:-}" ]; then
  echo "error: AWS_ACCESS_KEY_ID / AWS_SECRET_ACCESS_KEY are not set." >&2
  echo "       Export them, or create .env.deploy from .env.deploy.example." >&2
  exit 1
fi

echo "==> Pushing ${BRANCH} to ${REMOTE}"
git push "${REMOTE}" "${BRANCH}"

echo "==> Building Spring Boot jar"
./gradlew bootJar

echo "==> Packaging Lambda deployment zip"
rm -rf dist function.zip
mkdir -p dist
cp build/libs/*.jar dist/app.jar
cp run.sh dist/run.sh
chmod +x dist/run.sh
(cd dist && zip -r ../function.zip app.jar run.sh)

echo "==> Updating ${FUNCTION_NAME} in ${AWS_REGION}"
aws lambda update-function-code \
  --function-name "${FUNCTION_NAME}" \
  --zip-file fileb://function.zip \
  --region "${AWS_REGION}"

echo "==> Waiting for the update to finish applying"
aws lambda wait function-updated \
  --function-name "${FUNCTION_NAME}" \
  --region "${AWS_REGION}"

echo "==> Deploy complete"
