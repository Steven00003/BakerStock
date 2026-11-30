package com.bakerstock;

import java.lang.reflect.Field;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bakerstock.dominio.OrdenCompra;
import com.bakerstock.dominio.Producto;
import com.bakerstock.dominio.Venta;

import jakarta.persistence.Column;

import static org.assertj.core.api.Assertions.assertThat;

class EsquemaMonetarioTest {

	@Test
	@DisplayName("REQ-BAK-M11 precio de venta, total de venta y monto de orden usan escala 0")
	void camposMonetariosEnteros() throws Exception {
		assertThat(escala(Producto.class, "precioVenta")).isZero();
		assertThat(escala(Venta.class, "total")).isZero();
		assertThat(escala(OrdenCompra.class, "montoTotal")).isZero();
	}

	private int escala(Class<?> tipo, String campo) throws Exception {
		Field field = tipo.getDeclaredField(campo);
		Column columna = field.getAnnotation(Column.class);
		assertThat(columna).as("columna @Column en %s.%s", tipo.getSimpleName(), campo).isNotNull();
		return columna.scale();
	}
}
