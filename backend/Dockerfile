# syntax=docker/dockerfile:1

# The jar is the same for every processor, so it is built on the machine's own.
FROM --platform=$BUILDPLATFORM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src/main src/main
# Tests run before, in the pipeline. They need Docker themselves.
RUN --mount=type=cache,target=/root/.m2 sh mvnw -B -ntp package -Dmaven.test.skip=true \
    && cp target/backend-*.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --layers --destination layers

FROM eclipse-temurin:21-jre
RUN groupadd --gid 10001 app \
    && useradd --uid 10001 --gid app --no-create-home --shell /usr/sbin/nologin app \
    && install -d -o app -g app /data/uploads
WORKDIR /app
# From what changes least to what changes most, so that an update downloads only the last one.
COPY --from=build /src/layers/dependencies/ ./
COPY --from=build /src/layers/spring-boot-loader/ ./
COPY --from=build /src/layers/snapshot-dependencies/ ./
COPY --from=build /src/layers/application/ ./
# Registration stays closed unless the deployment opens it.
ENV UPLOAD_DIR=/data/uploads \
    REGISTRATION_OPEN=false \
    LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+ExitOnOutOfMemoryError"
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
