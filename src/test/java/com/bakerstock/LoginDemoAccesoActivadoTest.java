package com.bakerstock;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
		"bakerstock.demo-acceso=true",
		"bakerstock.seed-password=ClaveDemo123"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LoginDemoAccesoActivadoTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	@DisplayName("Con la bandera encendida, el login muestra el panel y las credenciales")
	void panelActivado() throws Exception {
		mockMvc.perform(get("/login"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("demo-acceso")))
				.andExpect(content().string(containsString("Acceso rápido para la sustentación")))
				.andExpect(content().string(containsString("ClaveDemo123")));
	}
}