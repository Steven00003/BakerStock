package com.bakerstock;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "bakerstock.demo-acceso=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LoginDemoAccesoDesactivadoTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	@DisplayName("Con la bandera apagada, el login no muestra el panel ni la contraseña")
	void panelDesactivado() throws Exception {
		mockMvc.perform(get("/login"))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString("demo-acceso"))))
				.andExpect(content().string(not(containsString("Acceso rápido para la sustentación"))))
				.andExpect(content().string(not(containsString("ClaveDemo123"))));
	}
}