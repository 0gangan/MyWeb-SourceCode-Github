# gansys 独立用户与认证服务镜像（服务器只拷贝本地 mvn package 的 jar）
FROM eclipse-temurin:21-jre

WORKDIR /app
COPY target/sys-server-0.1.0.jar /app/app.jar

EXPOSE 8084

# 服务器只有 1.6G 内存，限制堆大小给媒体容器留空间
ENTRYPOINT ["java", "-Xms32m", "-Xmx192m", "-jar", "/app/app.jar"]
