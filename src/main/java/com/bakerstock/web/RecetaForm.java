package com.bakerstock.web;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class RecetaForm {

	@NotBlank(message = "{validacion.receta.nombre.obligatorio}")
	private String nombre;

	@NotNull(message = "{validacion.receta.rendimiento.obligatorio}")
	@DecimalMin(value = "0", inclusive = false, message = "{validacion.receta.rendimiento.positivo}")
	private BigDecimal rendimiento;

	@NotBlank(message = "{validacion.receta.unidad.obligatoria}")
	private String unidadRendimiento;

	@NotNull(message = "{validacion.receta.insumos.obligatorios}")
	@Size(min = 1, message = "{validacion.receta.insumos.obligatorios}")
	@Valid
	private List<RecetaInsumoForm> insumos = new ArrayList<>(List.of(new RecetaInsumoForm()));

	public String getNombre() {
		return nombre;
	}

	public void setNombre(String nombre) {
		this.nombre = nombre;
	}

	public BigDecimal getRendimiento() {
		return rendimiento;
	}

	public void setRendimiento(BigDecimal rendimiento) {
		this.rendimiento = rendimiento;
	}

	public String getUnidadRendimiento() {
		return unidadRendimiento;
	}

	public void setUnidadRendimiento(String unidadRendimiento) {
		this.unidadRendimiento = unidadRendimiento;
	}

	public List<RecetaInsumoForm> getInsumos() {
		return insumos;
	}

	public void setInsumos(List<RecetaInsumoForm> insumos) {
		this.insumos = insumos;
	}
}