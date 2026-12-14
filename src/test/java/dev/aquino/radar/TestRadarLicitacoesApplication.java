package dev.aquino.radar;

import org.springframework.boot.SpringApplication;

public class TestRadarLicitacoesApplication {

	public static void main(String[] args) {
		SpringApplication.from(RadarLicitacoesApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
