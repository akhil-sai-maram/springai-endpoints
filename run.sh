#!/bin/sh
# Lambda Web Adapter handler: starts the Spring Boot app as a normal HTTP
# server. The adapter (attached as a layer, see template.yaml) translates
# Lambda Function URL invocations into HTTP requests against this server.
exec java -jar app.jar --server.port="${PORT:-8080}"
