FROM maven:3.9.9-eclipse-temurin-21 AS build

WORKDIR /workspace

COPY pom.xml ./
COPY src/main/ src/main/
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre-jammy AS runtime

WORKDIR /app

RUN groupadd --system --gid 10001 generator \
	&& useradd --system --uid 10001 --gid generator --home-dir /app --shell /usr/sbin/nologin generator

COPY --from=build --chown=10001:10001 \
	/workspace/target/order-generator.jar /app/order-generator.jar

USER 10001:10001

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/order-generator.jar"]
