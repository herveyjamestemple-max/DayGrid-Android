# DayGrid AI backend - production container image.
# Build context is the repository root:
#   docker build -f backend/Dockerfile -t daygrid-ai .
# The runtime image contains NO provider credentials; they are injected as
# environment variables at deploy time (see backend/DEPLOYMENT.md).

FROM gradle:8.7-jdk17 AS build
WORKDIR /src

# Standalone backend-only Gradle build (the Android app is not part of this image).
COPY backend/build.gradle.kts ./backend/build.gradle.kts
COPY backend/src ./backend/src
RUN printf '%s\n' \
      'pluginManagement { repositories { gradlePluginPortal(); mavenCentral() } }' \
      'dependencyResolutionManagement { repositories { mavenCentral() } }' \
      'rootProject.name = "daygrid-ai-backend"' \
      'include(":backend")' > settings.gradle.kts && \
    printf '%s\n' \
      'plugins { kotlin("jvm") version "1.9.23" apply false }' > build.gradle.kts && \
    gradle --no-daemon :backend:installDist && \
    gradle --no-daemon :backend:test

FROM eclipse-temurin:17-jre
RUN apt-get update && \
    apt-get install -y --no-install-recommends curl && \
    rm -rf /var/lib/apt/lists/* && \
    useradd --uid 10001 --create-home daygrid
WORKDIR /app
COPY --from=build /src/backend/build/install/backend /app

ENV DAYGRID_PORT=8787
# Resource-conscious JVM settings for a small always-on container.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -XX:+UseSerialGC"
EXPOSE 8787
USER daygrid
HEALTHCHECK --interval=30s --timeout=5s --start-period=20s --retries=3 \
    CMD curl -fsS http://127.0.0.1:8787/health || exit 1
ENTRYPOINT ["/app/bin/backend"]
