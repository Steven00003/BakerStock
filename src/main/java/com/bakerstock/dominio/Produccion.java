package com.bakerstock.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

@Entity
@Table(name = "produccion")
public class Produccion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@NotNull
	@ManyToOne(optional = false)
	@JoinColumn(name = "receta_id", nullable = false)
	private Receta receta;

	@NotNull
	@DecimalMin(value = "0", inclusive = false, message = "{validacion.produccion.cantidad.positiva}")
	@Column(name = "cantidad_obtenida", nullable = false, precision = 14, scale = 3)
	private BigDecimal cantidadObtenida;

	@Column(name = "costo_total", precision = 14, scale = 2)
	private BigDecimal costoTotal;

	@Column(name = "costo_unitario", precision = 14, scale = 2)
	private BigDecimal costoUnitario;

	@NotNull
	@Column(nullable = false)
	private LocalDate fecha;

@PrePersist
void asignarFecha() {
	if (fecha == null) {
		fecha = LocalDate.now(java.time.ZoneId.of("America/Bogota"));
	}
}

	@NotNull
	@ManyToOne(optional = false)
	@JoinColumn(name = "usuario_id", nullable = false)
	private Usuario usuario;

	public Long getId() {
		return id;
	}

	public Receta getReceta() {
		return receta;
	}

	public void setReceta(Receta receta) {
		this.receta = receta;
	}

	public BigDecimal getCantidadObtenida() {
		return cantidadObtenida;
	}

	public void setCantidadObtenida(BigDecimal cantidadObtenida) {
		this.cantidadObtenida = cantidadObtenida;
	}

	public BigDecimal getCostoTotal() {
		return costoTotal;
	}

	public void setCostoTotal(BigDecimal costoTotal) {
		this.costoTotal = costoTotal;
	}

	public BigDecimal getCostoUnitario() {
		return costoUnitario;
	}

	public void setCostoUnitario(BigDecimal costoUnitario) {
		this.costoUnitario = costoUnitario;
	}

	public LocalDate getFecha() {
		return fecha;
	}

	public void setFecha(LocalDate fecha) {
		this.fecha = fecha;
	}

	public Usuario getUsuario() {
		return usuario;
	}

	public void setUsuario(Usuario usuario) {
		this.usuario = usuario;
	}
}