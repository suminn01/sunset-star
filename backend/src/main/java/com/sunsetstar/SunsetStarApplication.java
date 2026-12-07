package com.sunsetstar;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableCaching
@EnableScheduling   // 정해진 시각에 저절로 도는 일(@Scheduled)을 켠다. 알림 스케줄러(F10)가 쓴다
public class SunsetStarApplication {

    public static void main(String[] args) {
        SpringApplication.run(SunsetStarApplication.class, args);
    }
}
