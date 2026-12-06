package cliente;

import java.nio.channels.NonReadableChannelException;
import java.util.List;
import java.util.Scanner;

import comun.Protocolo;

public class ClienteConsola implements IClienteUI {
	private final Scanner scanner = new Scanner(System.in);

	// ---------- Entrada ----------

	public String pedirServidor() {
		System.out.print("IP o nombre del servidor: ");
		return leer();
	}

	public String pedirNick() {
		System.out.print("Nick: ");
		return leer();
	}

	private String leer() {
		return scanner.hasNextLine() ? scanner.nextLine().trim() : null;
	}

	public Accion leerAccion() {
		String linea;
		while ((linea = leer()) != null) {
			if (linea.isEmpty()) {
				continue;
			}
			if (!linea.startsWith("/")) {
				return new Accion(Accion.Tipo.CHAT, linea);
			}
			String[] partes = linea.split("\\s+", 2);
			String arg = partes.length > 1 ? partes[1].trim() : "";
			switch (partes[0].toLowerCase()) {
			case "/empezar": return new Accion(Accion.Tipo.EMPEZAR);
			case "/votar":   return new Accion(Accion.Tipo.VOTAR, arg);
			case "/matar":   return new Accion(Accion.Tipo.MATAR, arg);
			case "/ver":     return new Accion(Accion.Tipo.VER, arg);
			case "/salir":   return new Accion(Accion.Tipo.SALIR);
			case "/revivir": return new Accion(Accion.Tipo.REVIVIR,arg);
			case "/ayuda":   mostrarAyuda(); break;      // solo afecta a la interfaz
			default:         System.out.println("Comando desconocido. Escribe /ayuda.");
			}
		}
		return null;
	}

	private void mostrarAyuda() {
		System.out.println("Comandos: /empezar  /votar nick  /matar nick  /revivir nick  /ver nick  /ayuda  /salir");
		System.out.println("Cualquier otro texto se envía como chat.");
	}

	// ---------- Salida ----------

	public void mostrarAviso(String texto) { System.out.println(texto); }
	public void mostrarBienvenida(String nick, boolean anfitrion) {
		System.out.println("== Conectado como " + nick + " ==");
		if (anfitrion) System.out.println("Eres el anfitrión: escribe /empezar cuando haya jugadores.");
		mostrarAyuda();
	}
	public void mostrarSala(List<String> jugadores) { System.out.println("En la sala: " + jugadores); }
	public void jugadorEntro(String nick) { System.out.println("-> " + nick + " ha entrado."); }
	public void jugadorSalio(String nick) { System.out.println("<- " + nick + " se ha ido."); }
	public void jugadorRevivio(String nick) {System.out.println("*** " + nick + " ha revivido. ***");}
	public void mostrarRol(String rol, List<String> companeros) {
		System.out.println("=== Tu rol es: " + rol + " ===");
		if (Protocolo.ROL_LOBO.equals(rol) && !companeros.isEmpty()) System.out.println("Compañeros: " + companeros);
	}
	public void cambioFase(String fase) { System.out.println("##### " + fase + " #####"); }
	public void mostrarVivos(List<String> vivos) { System.out.println("Siguen vivos: " + vivos); }
	public void mostrarChat(String canal, String autor, String texto) {
		System.out.println((Protocolo.CANAL_LOBOS.equals(canal) ? "[LOBOS] " : "") + autor + ": " + texto);
	}
	public void jugadorMuerto(String nick, String causa, String rol) {
		if(!rol.isEmpty())System.out.println("*** " + nick + " ha muerto (" + causa + "). Era " + rol + ". ***");
		else System.out.println("*** " + nick + " ha muerto (" + causa + "). ***");
	}
	public void mostrarVision(String nick, String rol) { System.out.println("[Visión] " + nick + " es " + rol + "."); }
	public void mostrarInfo(String texto) { System.out.println("[Info] " + texto); }
	public void mostrarError(String codigo, String texto) { System.out.println("[Error " + codigo + "] " + texto); }
	public void finPartida(String ganador, List<String> roles) {
		System.out.println("=== FIN: ganan " + ganador + " === " + roles);
	}
	public void desconectado(String motivo) {
		System.out.println("*** " + motivo);
		System.exit(0);      // el hilo principal puede estar bloqueado en el teclado
	}

	@Override
	public boolean crearSala() {
		String entrada;
		do {
			System.out.println("¿Quieres creear una sala nueva?(Y/N)");
			entrada=scanner.nextLine();
		}while(!entrada.toLowerCase().equals("y")&&!entrada.toLowerCase().equals("n")) ;
		return entrada.toLowerCase().equals("y");
		
	}

	@Override
	public void mostrarSalas(List<String> salas) {
		System.out.println("SALAS DISPONIBLES:");
		for(String sala:salas) {
			System.out.println(sala);
		}
		System.out.println();
		
	}

	@Override
	public String pedirIdSala() {
		System.out.println("Introduce un id de la lista:");
		return scanner.nextLine();
	}

	@Override
	public int pedirNumeroMaximo(int min) {
		System.out.println("¿Número máximo de jugadores?");
		boolean b=false;
		int n=-1;
		while(!b) {
			try {
				n=Integer.parseInt(scanner.nextLine());
				if(n>=min) {
					b=true;
				}
			} catch (Exception e) {
			}
		}
		return n;
		
	}

	@Override
	public int pedirNumeroLobos(int max) {
		System.out.println("¿Número de lobos?");
		boolean b=false;
		int n=-1;
		while(!b) {
			try {
				n=Integer.parseInt(scanner.nextLine());
				if(n>=1&&n<=max) {
					b=true;
				}
			} catch (Exception e) {
			}
		}
		return n;
	}

	@Override
	public int pedirNumeroBrujas(int max) {
		System.out.println("¿Número de brujas?");
		boolean b=false;
		int n=-1;
		while(!b) {
			try {
				n=Integer.parseInt(scanner.nextLine());
				if(n>=0&&n<=max) {
					b=true;
				}
			} catch (Exception e) {
			}
		}
		return n;
	}

	@Override
	public int pedirNumeroVidentes(int max) {
		System.out.println("¿Número de videntes?");
		boolean b=false;
		int n=-1;
		while(!b) {
			try {
				n=Integer.parseInt(scanner.nextLine());
				if(n>=0&&n<=max) {
					b=true;
				}
			} catch (Exception e) {
			}
		}
		return n;
	}

	@Override
	public String pedirNombreSala() {
		System.out.println("¿Nombre de la sala?");
		return scanner.nextLine();
	}
}