# 独立中国象棋后端镜像
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/xiangqi-backend-0.1.0.jar app.jar
EXPOSE 8080
# 小内存服务器：显式限制堆、元空间、代码缓存与直接内存，使用 SerialGC 降低常驻内存。
ENTRYPOINT ["java", "-Xms64m", "-Xmx192m", "-XX:+UseSerialGC", "-XX:MaxMetaspaceSize=128m", "-XX:ReservedCodeCacheSize=32m", "-XX:MaxDirectMemorySize=16m", "-Xss512k", "-XX:+ExitOnOutOfMemoryError", "-Dfile.encoding=UTF-8", "-jar", "/app/app.jar"]
