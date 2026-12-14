FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

ARG JAR_FILE=target/libra-sphere-1.0.0.jar

RUN addgroup -S librasphere && adduser -S librasphere -G librasphere \
    && mkdir -p /app/uploads/covers \
    && chown -R librasphere:librasphere /app

COPY --chown=librasphere:librasphere ${JAR_FILE} /app/app.jar

USER librasphere

EXPOSE 8080

ENV JAVA_OPTS="-Xms128m -Xmx320m -XX:+UseSerialGC -XX:MaxMetaspaceSize=128m"

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=5 \
  CMD wget -q --spider http://127.0.0.1:8080/api/v1/books || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
