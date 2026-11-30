package com.bakerstock.web;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class OrdenCompraForm {

	@NotNull(message = "{validacion.orden.proveedor.obligatorio}")
	private Long proveedorId;

	@NotNull(message = "{validacion.orden.fecha.obligatoria}")
	@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
	private LocalDate fecha = LocalDate.now(java.time.ZoneId.of("America/Bogota"));

	@NotNull(message = "{validacion.orden.detalles.obligatorios}")
	@Size(min = 1, message = "{validacion.orden.detalles.obligatorios}")
	@Valid
	private List<DetalleOrdenForm> detalles = new ArrayList<>(List.of(new DetalleOrdenForm()));

	public Long getProveedorId() {
		return proveedorId;
	}

	public void setProveedorId(Long proveedorId) {
		this.proveedorId = proveedorId;
	}

	public LocalDate getFecha() {
		return fecha;
	}

	public void setFecha(LocalDate fecha) {
		this.fecha = fecha;
	}

	public List<DetalleOrdenForm> getDetalles() {
		return detalles;
	}

	public void setDetalles(List<DetalleOrdenForm> detalles) {
		this.detalles = detalles;
	}
}