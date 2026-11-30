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
@Table(name = "detalle_orden_compra")
public class DetalleOrdenCompra {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@NotNull
	@ManyToOne(optional = false)
	@JoinColumn(name = "orden_compra_id", nullable = false)
	private OrdenCompra ordenCompra;

	@NotNull
	@ManyToOne(optional = false)
	@JoinColumn(name = "insumo_id", nullable = false)
	private Insumo insumo;

	@NotNull
	@DecimalMin(value = "0", inclusive = false, message = "{validacion.orden.cantidad.positiva}")
	@Column(nullable = false, precision = 14, scale = 3)
	private BigDecimal cantidad;

	@NotNull
	@DecimalMin(value = "0", inclusive = true, message = "{validacion.orden.costo.negativo}")
	@Column(name = "costo_unitario", nullable = false, precision = 14, scale = 3)
	private BigDecimal costoUnitario;

	public Long getId() {
		return id;
	}

	public OrdenCompra getOrdenCompra() {
		return ordenCompra;
	}

	public void setOrdenCompra(OrdenCompra ordenCompra) {
		this.ordenCompra = ordenCompra;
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

	public BigDecimal getCostoUnitario() {
		return costoUnitario;
	}

	public void setCostoUnitario(BigDecimal costoUnitario) {
		this.costoUnitario = costoUnitario;
	}
}