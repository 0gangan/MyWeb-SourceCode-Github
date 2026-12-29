# 《冰冷的她在醒来之前》独立后端镜像（Spring Boot 3 / Java 21）
# 运行容器固定 --memory=192m；JVM 参数按小内存实例调优，避免影响同机其它游戏。
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/coldher-backend-0.1.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", \
  "-Xms16m", \
  "-Xmx64m", \
  "-XX:+UseSerialGC", \
  "-XX:MaxMetaspaceSize=72m", \
  "-XX:ReservedCodeCacheSize=16m", \
  "-XX:MaxDirectMemorySize=8m", \
  "-Xss256k", \
  "-XX:+ExitOnOutOfMemoryError", \
  "-Dfile.encoding=UTF-8", \
  "-Duser.timezone=Asia/Shanghai", \
  "-jar", "/app/app.jar"]
