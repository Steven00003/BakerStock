package com.bakerstock.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "orden_compra")
public class OrdenCompra {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@NotNull
	@ManyToOne(optional = false)
	@JoinColumn(name = "proveedor_id", nullable = false)
	private Proveedor proveedor;

	@NotNull
	@Column(nullable = false)
	private LocalDate fecha;

	@NotNull
	@Column(name = "monto_total", nullable = false, precision = 14, scale = 0)
	private BigDecimal montoTotal = BigDecimal.ZERO;

	@NotNull
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, length = 40)
	private EstadoOrdenCompra estado = EstadoOrdenCompra.PENDIENTE_AUTORIZACION;

	@NotNull
	@ManyToOne(optional = false)
	@JoinColumn(name = "creada_por", nullable = false)
	private Usuario creadaPor;

	@ManyToOne
	@JoinColumn(name = "decidida_por")
	private Usuario decididaPor;

	@Column(name = "fecha_decision")
	private LocalDateTime fechaDecision;

	@Column(name = "motivo_rechazo", length = 500)
	private String motivoRechazo;

	@Size(min = 1)
	@OneToMany(mappedBy = "ordenCompra", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<DetalleOrdenCompra> detalles = new ArrayList<>();

	public Long getId() {
		return id;
	}

	public Proveedor getProveedor() {
		return proveedor;
	}

	public void setProveedor(Proveedor proveedor) {
		this.proveedor = proveedor;
	}

	public LocalDate getFecha() {
		return fecha;
	}

	public void setFecha(LocalDate fecha) {
		this.fecha = fecha;
	}

	public EstadoOrdenCompra getEstado() {
		return estado;
	}

	public void setEstado(EstadoOrdenCompra estado) {
		this.estado = estado;
	}

	public Usuario getCreadaPor() {
		return creadaPor;
	}

	public void setCreadaPor(Usuario creadaPor) {
		this.creadaPor = creadaPor;
	}

	public Usuario getDecididaPor() {
		return decididaPor;
	}

	public void setDecididaPor(Usuario decididaPor) {
		this.decididaPor = decididaPor;
	}

	public LocalDateTime getFechaDecision() {
		return fechaDecision;
	}

	public void setFechaDecision(LocalDateTime fechaDecision) {
		this.fechaDecision = fechaDecision;
	}

	public String getMotivoRechazo() {
		return motivoRechazo;
	}

	public void setMotivoRechazo(String motivoRechazo) {
		this.motivoRechazo = motivoRechazo;
	}

	public BigDecimal getMontoTotal() {
		return montoTotal == null ? calcularMontoTotal() : montoTotal;
	}

	public void setMontoTotal(BigDecimal montoTotal) {
		this.montoTotal = montoTotal.setScale(0, java.math.RoundingMode.HALF_UP);
	}

	public void recalcularMontoTotal() {
		setMontoTotal(calcularMontoTotal());
	}

	private BigDecimal calcularMontoTotal() {
		return detalles.stream()
				.map(d -> d.getCantidad().multiply(d.getCostoUnitario()))
				.reduce(BigDecimal.ZERO, BigDecimal::add)
				.setScale(0, java.math.RoundingMode.HALF_UP);
	}

	public List<DetalleOrdenCompra> getDetalles() {
		return detalles;
	}

	public void setDetalles(List<DetalleOrdenCompra> detalles) {
		this.detalles = detalles;
	}
}