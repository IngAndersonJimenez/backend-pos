# ============================================================================
# Backend POS (Java 27 / Spring Boot 4.2.0)
# Build multi-stage con usuario no-root para producción
# ============================================================================

# Etapa 1: Construcción
FROM eclipse-temurin:27-jdk AS build

WORKDIR /app

# Copiar wrapper y manifiesto primero para aprovechar la caché de capas
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline || true

# Copiar código fuente y compilar el JAR ejecutable
COPY src ./src
RUN ./mvnw -B -DskipTests clean package

# Etapa 2: Runtime ligero y seguro
FROM eclipse-temurin:27-jre AS runtime

RUN groupadd --system --gid 1001 appgroup && \
    useradd --system --uid 1001 --gid appgroup --no-create-home appuser

WORKDIR /app

COPY --from=build --chown=appuser:appgroup /app/target/*.jar app.jar

ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -Djava.awt.headless=true -Duser.timezone=America/Bogota" \
    SERVER_PORT=8094

EXPOSE 8094

USER appuser

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD bash -c 'exec 3<>/dev/tcp/127.0.0.1/${SERVER_PORT:-8094}' || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Dserver.port=${SERVER_PORT:-8094} -jar app.jar"]
