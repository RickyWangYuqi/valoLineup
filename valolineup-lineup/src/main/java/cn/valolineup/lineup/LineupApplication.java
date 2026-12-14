package cn.valolineup.lineup;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication(scanBasePackages = {"cn.valolineup.lineup", "cn.valolineup.common"})
@MapperScan("cn.valolineup.lineup.mapper")
@EnableFeignClients
public class LineupApplication {

    public static void main(String[] args) {
        SpringApplication.run(LineupApplication.class, args);
    }
}
