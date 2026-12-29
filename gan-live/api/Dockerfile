# ganlive-api 镜像：只拷贝本地 mvn package 构建好的 jar（服务器不构建源码）
FROM eclipse-temurin:21-jre

WORKDIR /app
COPY target/ganlive-api-0.0.1-SNAPSHOT.jar /app/app.jar

EXPOSE 8082

# 服务器只有 1.6G 内存：用 -Xmx256m 把 Java 堆封顶，避免挤占媒体容器
ENTRYPOINT ["java", "-Xms64m", "-Xmx256m", "-jar", "/app/app.jar"]
