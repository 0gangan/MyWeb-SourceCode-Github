# ---- 运行阶段：使用本地已打包的 jar，不在容器内构建 ----
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/awl-backend-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
# 2026-12-29：原先 `java -jar` 没有任何 JVM 上限，Java 21 在 3.5GB 主机上默认最大堆约 876MB。
# 显式限制堆、元空间、CodeCache、直接内存与线程栈，并配合 docker run --memory=384m
# （发布见 ops/deploy-avalon-backend.ps1）；不改时区，保持原有行为。
ENTRYPOINT ["java", "-Xms64m", "-Xmx192m", "-XX:+UseSerialGC", "-XX:MaxMetaspaceSize=128m", "-XX:ReservedCodeCacheSize=32m", "-XX:MaxDirectMemorySize=16m", "-Xss512k", "-XX:+ExitOnOutOfMemoryError", "-Dfile.encoding=UTF-8", "-jar", "/app/app.jar"]
