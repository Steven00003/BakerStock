package com.bakerstock.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.bakerstock.seguridad.ContrasenaTemporalInterceptor;

import java.time.Clock;

@Configuration
public class WebConfig implements WebMvcConfigurer {

	private final ContrasenaTemporalInterceptor interceptor;

	public WebConfig(ContrasenaTemporalInterceptor interceptor) {
		this.interceptor = interceptor;
	}

	@Bean
	public Clock clock() {
		return Clock.system(java.time.ZoneId.of("America/Bogota"));
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(interceptor);
	}
}