package com.agent.pub.pubagent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication(scanBasePackages = "com.agent.*.**")
public class PubAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(PubAgentApplication.class, args);
    }

}
