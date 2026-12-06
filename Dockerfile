FROM dhi.io/amazoncorretto:25-alpine3.24

LABEL org.opencontainers.image.title="torg-codex" \
      org.opencontainers.image.vendor="Paladins Inn" \
      org.opencontainers.image.source="https://github.com/Paladins-Inn/torg-codex" \
      org.opencontainers.image.licenses="AGPL-3.0-or-later"

COPY LICENSE CODE_OF_CONDUCT.md CONTRIBUTING.md SECURITY.md /
COPY torg-codex/target/app.jar /app.jar

WORKDIR /
EXPOSE 8080 8081

ENTRYPOINT ["java", "-jar", "/app.jar"]
