package com.bakerstock.web;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;


public class InsumoForm {

	@NotBlank(message = "{validacion.insumo.nombre.obligatorio}")
	private String nombre;

	/**
	 * RN-01: la unidad base solo puede ser g, ml o unidad.
	 */
	@NotBlank(message = "{validacion.insumo.unidad.obligatoria}")
	@Pattern(regexp = "G|ML|UNIDAD", message = "{validacion.insumo.unidad.invalida}")
	private String unidadBase;

	@NotBlank(message = "{validacion.insumo.categoria.obligatoria}")
	@Pattern(regexp = "HARINAS|LACTEOS_Y_HUEVOS|GRASAS|LEVADURAS_Y_AGENTES|AZUCARES|RELLENOS_Y_FRUTAS|EMPAQUES|OTROS",
			message = "{validacion.insumo.categoria.invalida}")
	private String categoria;

	@NotNull(message = "{validacion.insumo.stock.obligatorio}")
	private BigDecimal stockMinimo;

	public String getNombre() {
		return nombre;
	}

	public void setNombre(String nombre) {
		this.nombre = nombre;
	}

	public String getUnidadBase() {
		return unidadBase;
	}

	public void setUnidadBase(String unidadBase) {
		this.unidadBase = unidadBase;
	}

	public String getCategoria() {
		return categoria;
	}

	public void setCategoria(String categoria) {
		this.categoria = categoria;
	}

	public BigDecimal getStockMinimo() {
		return stockMinimo;
	}

	public void setStockMinimo(BigDecimal stockMinimo) {
		this.stockMinimo = stockMinimo;
	}

}
