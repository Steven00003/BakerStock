package com.bakerstock;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bakerstock.web.Dinero;

import static org.assertj.core.api.Assertions.assertThat;

class DineroTest {

	private final Dinero dinero = new Dinero();

	@Test
	@DisplayName("Dinero: 0 pesos")
	void cero() {
		assertThat(dinero.pesos(BigDecimal.ZERO)).isEqualTo("$0");
	}

	@Test
	@DisplayName("Dinero: 999 pesos")
	void novecientosNoventaYNueve() {
		assertThat(dinero.pesos(new BigDecimal("999"))).isEqualTo("$999");
	}

	@Test
	@DisplayName("Dinero: 1.000 pesos")
	void mil() {
		assertThat(dinero.pesos(new BigDecimal("1000"))).isEqualTo("$1.000");
	}

	@Test
	@DisplayName("Dinero: 1.250.000 pesos")
	void millonDoscientosCincuentaMil() {
		assertThat(dinero.pesos(new BigDecimal("1250000"))).isEqualTo("$1.250.000");
	}

	@Test
	@DisplayName("Dinero: negativo")
	void negativo() {
		assertThat(dinero.pesos(new BigDecimal("-1500"))).isEqualTo("$-1.500");
	}

	@Test
	@DisplayName("Dinero: decimales se redondean")
	void decimales() {
		assertThat(dinero.pesos(new BigDecimal("1234.56"))).isEqualTo("$1.235");
	}

	@Test
	@DisplayName("Dinero: costo con decimales")
	void costoConDecimales() {
		assertThat(dinero.costo(new BigDecimal("3.20"))).isEqualTo("3,20 COP");
	}

	@Test
	@DisplayName("Dinero: costo entero sin decimales")
	void costoEntero() {
		assertThat(dinero.costo(new BigDecimal("1500"))).isEqualTo("1.500 COP");
	}

	@Test
	@DisplayName("Dinero: número plano para CSV")
	void numeroPlano() {
		assertThat(dinero.numeroPlano(new BigDecimal("1250000.99"))).isEqualTo("1250000.99");
	}
}