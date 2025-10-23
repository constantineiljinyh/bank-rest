package com.paatom.bankrest;

import com.paatom.bankrest.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class BankRestApplicationTests {

	@TestConfiguration
	static class TestBeans {
		@Bean(name = "testUserDetailsService")
		@Primary
		UserDetailsService userDetailsServiceTest() {
			var u = User.withUsername("noop").password("{noop}x").roles("USER").build();
			return new InMemoryUserDetailsManager(u);
		}

		@Bean(name = "testJwtService")
		@Primary
		JwtService jwtService() {
			String secretB64 = "PDhtfFT2bdEiq9FHGQrTrq2W5SKIPzys45594P/6TTo=";
			long expirationMs = 3_600_000L;
			return new com.paatom.bankrest.security.JwtServiceImpl(secretB64, expirationMs);
		}
	}

	@Test void contextLoads() {}
}