package cliente;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import comun.Mensaje;
import comun.Protocolo;


public class Listener {

	private final IClienteUI ui;
	private ClienteConexion conexion;
	private volatile String idRecibido=null;
	private volatile String idSala=null;
	private volatile String nick = "";
	private volatile boolean anfitrion=false;
	private volatile String fase = "";
	private volatile String rol = "";
	private volatile boolean terminado = false;
	private volatile boolean unido = false;
	private volatile boolean esperandoUnion=false;
	private volatile boolean vivo = true;
	private volatile boolean brujaMatado=false;
	private volatile boolean brujaRevivido=false;
	private volatile boolean loboMatado=false;
	private volatile boolean votado=false;
	private volatile boolean videnteVisto=false;
	private volatile List<String> compañeros=new ArrayList<>();
	private volatile List<String> sala=new ArrayList<>();
	private volatile List<String> jugadoresVivos = new ArrayList<>();

	
	public static void main(String[] args) {
		new Listener(new ClienteConsola()).ejecutar();
	}

	public Listener(IClienteUI ui) {
		this.ui = ui;
	}


	public void ejecutar() {
		try {
			if (!conectar()) {
				return;
			}
			if(ui.crearSala()) {
				if(!crearSala()||!unirse()) {
					return;
				}
				
			}else {
				while (!unido) {
					idRecibido=ui.pedirIdSala();
					if(!unirse()) {
						return;
					}
					
				}
			}
			
			Accion accion;
			while (!terminado && (accion = ui.leerAccion()) != null) {
				String error = procesar(accion);
				if (error != null) {
					ui.mostrarAviso(error);
				}
			}
		} finally {
			cerrar();
		}
	}

	public boolean crearSala() {
		String nombre=ui.pedirNombreSala();
		int maxJ=ui.pedirNumeroMaximo(5);
		int lob=ui.pedirNumeroLobos((int) (0.2*maxJ));//provisional
		int bru=ui.pedirNumeroBrujas((int) (0.2*maxJ));
		int vid=ui.pedirNumeroVidentes((int) (0.2*maxJ));
		List<String> args=new ArrayList<>();
		args.add(nombre);
		args.add(""+maxJ);
		args.add(""+lob);
		args.add(""+bru);
		args.add(""+vid);
		if(idSala==null) {
			conexion.enviar(new Mensaje(Protocolo.CREARSALA,args));
			while(idRecibido==null) {
				try {
					Thread.sleep(50);  
				} catch (InterruptedException e) {
					return false;
				}
			}
			return true;
		}else {
			conexion.enviar(new Mensaje(Protocolo.EDITARSALA,args));
			return true;
		}
		
		
	}
	
	public void cerrar() {
		terminado = true;
		if (conexion != null) {
			conexion.enviar(new Mensaje(Protocolo.SALIR));   
			conexion.cerrar(null);                           
		}
	}
	
	private boolean conectar() {
		while (true) {
			String host = ui.pedirServidor();
			if (host == null) {
				return false;
			}
			if (!host.isEmpty()) {
				
			ClienteConexion conexion = new ClienteConexion(this, host);
			try {
				conexion.conectar();
			} catch (IOException e) {
				ui.mostrarAviso("No se pudo conectar: " + e.getMessage());
				continue;
			}
			this.conexion = conexion;
			Thread hilo = new Thread(this.conexion);
			hilo.start();
			return true;
		}}
	}

	private boolean unirse() {
		while (!terminado) {
			if (unido) {
				this.idSala=idRecibido;
				return true;
			}
			if (!esperandoUnion) {
				String nick = ui.pedirNick();
				if (nick == null) {
					return false;
				}
				if (!Protocolo.nickValido(nick)) {
					ui.mostrarAviso("Nick no válido (1-16 caracteres: letras sin tilde, números y _).");
				} else {
					esperandoUnion = true;
					List<String> args=new ArrayList<>();
					args.add(idRecibido);
					args.add(nick);
					conexion.enviar(new Mensaje(Protocolo.UNIRSE, args));
				}
			} else {
				try {
					Thread.sleep(50);  
				} catch (InterruptedException e) {
					return false;
				}
			}
		}
		return false;
	}

	private String procesar(Accion a) {
		switch (a.getTipo()) {
		case EMPEZAR:
			if (!fase.isEmpty()) {
				return "La partida ya ha empezado.";
			}
			conexion.enviar(new Mensaje(Protocolo.EMPEZAR));
			return null;
		case CHAT:
			if (!vivo) {
				return "Los muertos no pueden hablar.";
			}
			if (fase.equals(Protocolo.FASE_NOCHE) && !Protocolo.ROL_LOBO.equals(rol)) {
				return "De noche solo hablan los lobos.";
			}
			conexion.enviar(new Mensaje(Protocolo.CHAT, a.getArgumento()));
			return null;
		case VOTAR:
			return actuar(Protocolo.VOTAR, Protocolo.FASE_VOTACION, null, a.getArgumento());
		case MATAR:
			return actuar(Protocolo.MATAR, Protocolo.FASE_NOCHE, Protocolo.ROLESREQ_MATAR, a.getArgumento());
		case VER:
			return actuar(Protocolo.VER, Protocolo.FASE_NOCHE, Protocolo.ROLESREQ_VER, a.getArgumento());
		case REVIVIR:
			return actuar(Protocolo.REVIVIR, Protocolo.FASE_NOCHE, Protocolo.ROLESREQ_REVIVIR, a.getArgumento());
		case SALIR:
			terminado = true;
			conexion.enviar(new Mensaje(Protocolo.SALIR));
			return null;
		default:
			return "Acción desconocida.";
		}
	}

	private String actuar(String comando, String faseReq,List<String>rolReq, String objetivo) {
		if (fase.isEmpty()) return "La partida aún no ha empezado.";
		if (!vivo) return "Estás muerto.";
		if (!fase.equals(faseReq)) return "Eso solo se puede hacer en la fase " + faseReq + ".";
		if (rolReq != null && !rolReq.contains(rol)) return "Tu rol (" + rol + ") no puede hacer eso.";
		if (!Protocolo.nickValido(objetivo)) return "Indica el nick del jugador.";
		if(comando.equals(Protocolo.REVIVIR) && jugadoresVivos.contains(objetivo)) return objetivo + " ya está vivo.";
		if (!comando.equals(Protocolo.REVIVIR) && !jugadoresVivos.contains(objetivo)) return objetivo + " no está entre los vivos.";
		if(comando.equals(Protocolo.MATAR)&&compañeros.contains(objetivo)) return objetivo+" es tu compañero.";
		if(comando.equals(Protocolo.MATAR) && rol.equals(Protocolo.ROL_BRUJA) && brujaMatado)return "No puedes matar otra vez en esta partida.";
		if(comando.equals(Protocolo.MATAR) && rol.equals(Protocolo.ROL_LOBO) && loboMatado)return "No puedes matar otra vez en esta noche.";
		if(comando.equals(Protocolo.VER) && rol.equals(Protocolo.ROL_VIDENTE) && videnteVisto)return "No puedes ver otra vez en esta noche.";
		if(comando.equals(Protocolo.VOTAR) && votado)return "No puedes votar otra vez en este día.";
		if(comando.equals(Protocolo.REVIVIR) && rol.equals(Protocolo.ROL_BRUJA) && brujaRevivido)return "No puedes revivir otra vez en esta partida.";
		
		if(comando.equals(Protocolo.MATAR) && rol.equals(Protocolo.ROL_LOBO)) {
			loboMatado=true;
		}
		if(comando.equals(Protocolo.VOTAR)) {
			votado=true;
		}
		if(comando.equals(Protocolo.VER)) {
			videnteVisto=true;
		}
		conexion.enviar(new Mensaje(comando, objetivo));
		return null;
	}


	public void gestionar(Mensaje m) {
		switch(m.getComando()) {
		case Protocolo.BIENVENIDA:
			nick=m.getArg(0);
			anfitrion=Integer.parseInt(m.getArg(1))==1;
			unido=true;
			ui.mostrarBienvenida(nick, anfitrion);
			break;
		case Protocolo.SALA:
			sala=m.getArgs();
			ui.mostrarSala(sala);
			break;
		case Protocolo.SALACREADA:
			idRecibido=m.getArg(0);
			break;
		case Protocolo.SALIO:
			sala.remove(m.getArg(0));
			ui.jugadorSalio(m.getArg(0));
			
			break;
		case Protocolo.ENTRO:
			sala.add(m.getArg(0));
			ui.jugadorEntro(m.getArg(0));
			break;
		case Protocolo.ROL:
			rol=m.getArg(0);
			compañeros=m.getArgsDesde(1);
			ui.mostrarRol(rol, compañeros);
			break;
		case Protocolo.FASE:
			fase=m.getArg(0);
			if(fase.equals(Protocolo.FASE_VOTACION)) {
				votado=false;
			}
			if(rol.equals(Protocolo.ROL_LOBO) && fase.equals(Protocolo.FASE_NOCHE)) {
				loboMatado=false;
			}
			if(rol.equals(Protocolo.ROL_VIDENTE) && fase.equals(Protocolo.FASE_NOCHE)) {
				videnteVisto=false;
			}
			ui.cambioFase(fase);
			
			break;
		case Protocolo.VIVOS:
			jugadoresVivos=m.getArgs();
			ui.mostrarVivos(jugadoresVivos);
			break;
		case Protocolo.CHAT:
			ui.mostrarChat(m.getArg(0), m.getArg(1), m.getArg(2));
			break;
		case Protocolo.MUERTO:
			jugadoresVivos.remove(m.getArg(0));
			if(m.numArgs()==3)ui.jugadorMuerto(m.getArg(0), m.getArg(1), m.getArg(2));
			else ui.jugadorMuerto(m.getArg(0), m.getArg(1), "");
			if(m.getArg(0).equals(nick))vivo=false;
			break;
		case Protocolo.REVIVIO:
			jugadoresVivos.add(m.getArg(0));
			ui.jugadorRevivio(m.getArg(0));
			if(m.getArg(0).equals(nick))vivo=true;
			break;
		case Protocolo.VISION:
			ui.mostrarVision(m.getArg(0), m.getArg(1));
			break;
		case Protocolo.BRUJA_REVIVIDO:
			brujaRevivido=true;
			break;
		case Protocolo.BRUJA_MATADO:
			brujaMatado=true;
			break;
		case Protocolo.INFO:
			ui.mostrarInfo(m.getArg(0));
			break;
		case Protocolo.ERROR:
			
			ui.mostrarError(m.getArg(0), m.getArg(1));
			if(m.getArg(0).equals(Protocolo.ERR_NICK_EN_USO) || m.getArg(0).equals(Protocolo.ERR_NICK_INVALIDO))esperandoUnion=false;
			break;
		case Protocolo.FIN:
			ui.finPartida(m.getArg(0), m.getArgsDesde(1));
			break;
		default:
			break;
		}
	}

	public void desconectar(String motivo) {
		ui.desconectado(motivo);
	}

}