# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
FROM dhi.io/amazoncorretto:25-alpine3.24

LABEL org.opencontainers.image.title="dcis" \
      org.opencontainers.image.description="Delphi Council Information System (DCIS)" \
      org.opencontainers.image.vendor="Paladins Inn" \
      org.opencontainers.image.source="https://github.com/Paladins-Inn/torg" \
      org.opencontainers.image.licenses="AGPL-3.0-or-later"

ENV TZ=UTC
EXPOSE 8080 8081
ENTRYPOINT ["java", "-jar", "-Dfile.encoding=UTF-8", "-XX:+CrashOnOutOfMemoryError", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-XX:InitialRAMPercentage=25.0", "-XX:+ExitOnOutOfMemoryError", "-XX:+HeapDumpOnOutOfMemoryError", "-XX:HeapDumpPath=/dumps", "-XX:+UseG1GC", "-XX:+AlwaysPreTouch", "-Djava.security.egd=file:/dev/urandom", "-Dio.netty.transport.noNative=true", "/app.jar"]

WORKDIR /
COPY target/app.jar /
