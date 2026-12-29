package com.awalong;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 阿瓦隆桌游网页版 - 后端启动入口。
 */
@SpringBootApplication
@MapperScan(value = "com.awalong", annotationClass = Mapper.class)
public class AwlongApplication {

    public static void main(String[] args) {
        SpringApplication.run(AwlongApplication.class, args);
    }
}
