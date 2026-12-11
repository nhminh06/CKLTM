package com.exam.gateway;

import com.exam.gateway.util.NetworkUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class RmiClientGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(RmiClientGatewayApplication.class, args);
    }

    @Bean
    CommandLineRunner startupLogger(
            @Value("${server.port:8080}") int serverPort,
            @Value("${rmi.server.ip:127.0.0.1}") String rmiIp,
            @Value("${rmi.server.port:1099}") int rmiPort) {
        return args -> {
            String lanIp = NetworkUtils.getLocalLanIpAddress();
            System.out.println("====================================================================");
            System.out.println("  WAYGROUND RMI CLIENT GATEWAY - DA SAN SANG");
            System.out.println("====================================================================");
            System.out.println("  REST API (Local)      : http://localhost:" + serverPort + "/api");
            System.out.println("  REST API (LAN)        : http://" + lanIp + ":" + serverPort + "/api");
            System.out.println("  Ket noi toi RMI Server: rmi://" + rmiIp + ":" + rmiPort + "/ExamRmiService");
            System.out.println("====================================================================");
        };
    }
}
