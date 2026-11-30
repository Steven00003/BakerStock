package com.bakerstock.web;

import java.util.ArrayList;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

public class RecepcionCompraForm {

	@Size(min = 1, message = "DATO_INVALIDO")
	@Valid
	private List<RecepcionDetalleForm> detalles = new ArrayList<>();

	public List<RecepcionDetalleForm> getDetalles() {
		return detalles;
	}

	public void setDetalles(List<RecepcionDetalleForm> detalles) {
		this.detalles = detalles;
	}

	// Alias para formularios que usen el nombre "recepciones".
	public List<RecepcionDetalleForm> getRecepciones() {
		return detalles;
	}

	public void setRecepciones(List<RecepcionDetalleForm> recepciones) {
		this.detalles = recepciones;
	}
}