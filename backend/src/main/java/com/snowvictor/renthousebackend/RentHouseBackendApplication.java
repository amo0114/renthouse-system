package com.snowvictor.renthousebackend;

import org.dromara.x.file.storage.spring.EnableFileStorage;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@EnableAsync
@EnableFileStorage
@SpringBootApplication
public class RentHouseBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(RentHouseBackendApplication.class, args);
    }

}
