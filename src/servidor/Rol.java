package servidor;

import comun.Protocolo;

/** Roles del juego. El texto que viaja por la red es siempre el de Protocolo.ROL_*. */
public enum Rol {
	LOBO(Protocolo.ROL_LOBO),
	ALDEANO(Protocolo.ROL_ALDEANO),
	VIDENTE(Protocolo.ROL_VIDENTE),
	BRUJA(Protocolo.ROL_BRUJA);

	private final String codigo;

	Rol(String codigo) {
		this.codigo = codigo;
	}

	public String getCodigo() {
		return codigo;
	}

	public boolean esLobo() {
		return this == LOBO;
	}
}
