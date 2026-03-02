package com.snowvictor.renthousebackend;

import lombok.extern.slf4j.Slf4j;
import org.dromara.x.file.storage.spring.EnableFileStorage;
import org.mybatis.spring.annotation.MapperScan;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.context.WebServerApplicationContext;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@EnableAsync
@EnableFileStorage
@SpringBootApplication
public class RentHouseBackendApplication {
    private static final Logger log = LoggerFactory.getLogger(RentHouseBackendApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(RentHouseBackendApplication.class, args);
    }

    @Bean
    CommandLineRunner commandLineRunner(ApplicationContext context) {
        return args -> {

            WebServerApplicationContext webContext = (WebServerApplicationContext) context;

            int port = webContext.getWebServer().getPort();
            String host = "localhost"; // 默认值

            try {
                host = java.net.InetAddress.getLocalHost().getHostAddress();
            } catch (Exception ignored) {}

            log.info("""
                
╔════════════════════════════════════════════════════╗
║          ♥ 此心安处 · 启动成功！                      ║
║          时间: {}                                   ║
║          Local:  http://localhost:{}               ║
║          Network: http://{}:{}                     ║
╚════════════════════════════════════════════════════╝
""", new java.util.Date(), port, host, port);

            log.info("RentHouse 系统启动完成，可以开始处理请求");
        };
    }

}
