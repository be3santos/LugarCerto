package com.ingressos;

import org.springframework.boot.SpringApplication;

public class TestIngressosApplication {

	public static void main(String[] args) {
		SpringApplication.from(IngressosApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
