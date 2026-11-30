package com.bakerstock.dominio;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

@Entity
@Table(name = "receta_insumo")
public class RecetaInsumo {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@NotNull
	@ManyToOne(optional = false)
	@JoinColumn(name = "receta_id", nullable = false)
	private Receta receta;

	@NotNull
	@ManyToOne(optional = false)
	@JoinColumn(name = "insumo_id", nullable = false)
	private Insumo insumo;

	@NotNull
	@DecimalMin(value = "0", inclusive = false, message = "{validacion.receta.cantidad.positiva}")
	@Column(nullable = false, precision = 14, scale = 3)
	private BigDecimal cantidad;

	public Long getId() {
		return id;
	}

	public Receta getReceta() {
		return receta;
	}

	public void setReceta(Receta receta) {
		this.receta = receta;
	}

	public Insumo getInsumo() {
		return insumo;
	}

	public void setInsumo(Insumo insumo) {
		this.insumo = insumo;
	}

	public BigDecimal getCantidad() {
		return cantidad;
	}

	public void setCantidad(BigDecimal cantidad) {
		this.cantidad = cantidad;
	}
}