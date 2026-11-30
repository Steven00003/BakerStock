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
@Table(name = "venta_linea")
public class VentaLinea {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@NotNull
	@ManyToOne(optional = false)
	@JoinColumn(name = "venta_id", nullable = false)
	private Venta venta;

	@NotNull
	@ManyToOne(optional = false)
	@JoinColumn(name = "producto_id", nullable = false)
	private Producto producto;

	@NotNull
	@DecimalMin(value = "0", inclusive = false, message = "{validacion.venta.cantidad.positiva}")
	@Column(nullable = false, precision = 14, scale = 3)
	private BigDecimal cantidad;

	@NotNull
	@DecimalMin(value = "0", inclusive = true, message = "{validacion.venta.cantidad.positiva}")
	@Column(name = "precio_unitario", nullable = false, precision = 14, scale = 3)
	private BigDecimal precioUnitario;

	@NotNull
	@Column(nullable = false, precision = 14, scale = 3)
	private BigDecimal subtotal;

	public Long getId() {
		return id;
	}

	public Venta getVenta() {
		return venta;
	}

	public void setVenta(Venta venta) {
		this.venta = venta;
	}

	public Producto getProducto() {
		return producto;
	}

	public void setProducto(Producto producto) {
		this.producto = producto;
	}

	public BigDecimal getCantidad() {
		return cantidad;
	}

	public void setCantidad(BigDecimal cantidad) {
		this.cantidad = cantidad;
	}

	public BigDecimal getPrecioUnitario() {
		return precioUnitario;
	}

	public void setPrecioUnitario(BigDecimal precioUnitario) {
		this.precioUnitario = precioUnitario;
	}

	public BigDecimal getSubtotal() {
		return subtotal;
	}

	public void setSubtotal(BigDecimal subtotal) {
		this.subtotal = subtotal;
	}
}