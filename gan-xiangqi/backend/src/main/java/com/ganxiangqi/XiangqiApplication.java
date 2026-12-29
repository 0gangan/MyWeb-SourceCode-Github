package com.ganxiangqi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 中国象棋独立后端（local/gan-xiangqi）。
 */
@SpringBootApplication
@EnableScheduling
public class XiangqiApplication {

    public static void main(String[] args) {
        SpringApplication.run(XiangqiApplication.class, args);
    }
}
