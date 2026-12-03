FROM amazoncorretto:21-alpine-jdk

# Git Args
ARG COMMIT_HASH
ARG VERSION

LABEL de.gematik.vendor="gematik GmbH" \
      maintainer="software-development@gematik.de" \
      de.gematik.app="vsdm-client-simservice" \
      de.gematik.git-repo-name="https://github.com/gematik/ti2.0-testhub" \
      de.gematik.commit-sha=$COMMIT_HASH \
      de.gematik.version=$VERSION

WORKDIR /app

EXPOSE 80

COPY target/vsdm-client-simservice-*.jar /app/vsdm-client-simservice.jar
COPY src/main/resources/tigerProxy.jks /app/tigerProxy.jks
ENTRYPOINT ["java", "-Djavax.net.ssl.trustStore=/app/tigerProxy.jks", "-Djavax.net.ssl.trustStorePassword=gematik", "-jar", "/app/vsdm-client-simservice.jar"]
