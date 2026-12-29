# 独立中国象棋后端镜像
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/xiangqi-backend-0.1.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
