# ---- 运行阶段：使用本地已打包的 jar，不在容器内构建 ----
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/awl-backend-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
