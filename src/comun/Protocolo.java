package comun;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Constantes del protocolo "El pueblo duerme". Cliente y servidor deben usar
 * SIEMPRE estas constantes en lugar de escribir las cadenas a mano.
 *
 * Formato de cada mensaje (una linea de texto UTF-8 terminada en '\n'):
 *     COMANDO|arg1|arg2|...
 * Ver PROTOCOLO.md para el detalle de cada mensaje.
 */
public final class Protocolo {

    private Protocolo() {
    }

    // ---- Parametros generales ----
    public static final int PUERTO_POR_DEFECTO = 5000;
    public static final char SEPARADOR = '|';
    public static final int MIN_JUGADORES = 4;
    public static final int MAX_JUGADORES = 10;
    public static final int MAX_LONGITUD_CHAT = 200;
    private static final Pattern NICK = Pattern.compile("[A-Za-z0-9_]{1,16}");
    public static final String ANFITRION = "ANFITRION"; // ANFITRION|nick
    public static final String SALAS = "SALAS";
    public static final String CONFIG = "CONFIG";
    public static final String ESTADO_ESPERANDO = "ESPERANDO";
    public static final String ESTADO_EN_CURSO = "EN_CURSO";

    // ---- Cliente -> Servidor ----
    public static final String CREARSALA="CREARSALA";
    public static final String EDITARSALA="EDITARSALA";
    public static final String UNIRSE = "UNIRSE";   // UNIRSE|sala|nick
    public static final String EMPEZAR = "EMPEZAR"; // EMPEZAR  (solo anfitrion)
    public static final String CHAT = "CHAT";       // CHAT|texto
    public static final String VOTAR = "VOTAR";     // VOTAR|nick   (fase VOTACION)
    public static final String PASAR = "PASAR";     // PASAR        (fase VOTACION)
    public static final String MATAR = "MATAR";     // MATAR|nick   (lobos, fase NOCHE)
    public static final String VER = "VER";         // VER|nick     (vidente, fase NOCHE)
    public static final String SALIR = "SALIR";     // SALIR
    public static final String REVIVIR="REVIVIR";	//REVIVIR|nick
    
    

    // ---- Servidor -> Cliente ----
    public static final String BIENVENIDA = "BIENVENIDA"; // BIENVENIDA|nick|esAnfitrion(0/1)
    public static final String SALACREADA= "SALACREADA";
    public static final String SALA = "SALA";             // SALA|nick1|nick2|...
    public static final String ENTRO = "ENTRO";           // ENTRO|nick
    public static final String SALIO = "SALIO";           // SALIO|nick
    public static final String ROL = "ROL";               // ROL|rol|companero1|...
    public static final String FASE = "FASE";             // FASE|fase
    public static final String VIVOS = "VIVOS";           // VIVOS|nick1|nick2|...
    public static final String VOTO = "VOTO";             // VOTO|votante|elegido
    // CHAT|canal|autor|texto (el servidor reenvia con este formato)
    public static final String MUERTO = "MUERTO";         // MUERTO|nick|causa|lobo(opcional)
    public static final String SIN_MUERTE = "SIN_MUERTE"; // SIN_MUERTE|causa
    public static final String VISION = "VISION";         // VISION|nick|rol
    public static final String INFO = "INFO";             // INFO|texto
    public static final String ERROR = "ERROR";           // ERROR|codigo|texto
    public static final String FIN = "FIN";               // FIN|ganador|nick=ROL|nick=ROL...
    public static final String REVIVIO="REVIVIO";		  // REVIVIO|nick
    public static final String BRUJA_SALVADO="BRUJA_REV"; //BRUJA_REV
    public static final String BRUJA_MATADO="BRUJA_MAT"; //BRUJA_MAT

    // ---- Valores ----
    public static final String ROL_LOBO = "LOBO";
    public static final String ROL_ALDEANO = "ALDEANO";
    public static final String ROL_VIDENTE = "VIDENTE";
    public static final String ROL_BRUJA="BRUJA";
    
    
    public static final List<String> ROLESREQ_MATAR=List.of(ROL_LOBO,ROL_BRUJA);
    public static final List<String> ROLESREQ_REVIVIR=List.of(ROL_BRUJA);
    public static final List<String> ROLESREQ_VER=List.of(ROL_VIDENTE);


    
    public static final String COMENZAR="COMENZAR";

    public static final String FASE_NOCHE = "NOCHE";
    public static final String FASE_DEBATE = "DEBATE";
    public static final String FASE_VOTACION = "VOTACION";

    public static final String CANAL_TODOS = "TODOS";
    public static final String CANAL_LOBOS = "LOBOS";

    public static final String CAUSA_NOCHE = "NOCHE";
    public static final String CAUSA_VOTO = "VOTO";
    public static final String CAUSA_DESCONEXION="DESCONECTADO";

    public static final String GANA_PUEBLO = "PUEBLO";
    public static final String GANAN_LOBOS = "LOBOS";
    public static final String CANAL_MUERTOS = "MUERTOS";

    // ---- Codigos de error (ERROR|codigo|texto) ----
    public static final String ERR_NICK_INVALIDO = "NICK_INVALIDO";
    public static final String ERR_NICK_EN_USO = "NICK_EN_USO";
    public static final String ERR_SALA_LLENA = "SALA_LLENA";
    public static final String ERR_PARTIDA_EN_CURSO = "PARTIDA_EN_CURSO";
    public static final String ERR_NO_ANFITRION = "NO_ANFITRION";
    public static final String ERR_FALTAN_JUGADORES = "FALTAN_JUGADORES";
    public static final String ERR_FUERA_DE_FASE = "FUERA_DE_FASE";
    public static final String ERR_NO_PERMITIDO = "NO_PERMITIDO";
    public static final String ERR_JUGADOR_NO_VALIDO = "JUGADOR_NO_VALIDO";
    public static final String ERR_COMANDO_DESCONOCIDO = "COMANDO_DESCONOCIDO";
    public static final String ERR_NO_UNIDO = "NO_UNIDO";
    public static final String ERR_SALA_NO_EXISTE = "SALA_NO_EXISTE";
    public static final String ERR_CONFIG_INVALIDA = "CONFIG_INVALIDA";

    /** Un nick valido: 1 a 16 caracteres entre letras (sin tildes), numeros y '_'. */
    public static boolean nickValido(String nick) {
        return nick != null && NICK.matcher(nick).matches();
    }

    /**
     * Limpia un texto libre (chat, nombres...) para que no rompa el formato:
     * quita saltos de linea, sustituye '|' y recorta la longitud.
     */
    public static String limpiarTexto(String texto) {
        if (texto == null) {
            return "";
        }
        String t = texto.replace('\r', ' ').replace('\n', ' ').replace(SEPARADOR, '/').trim();
        if (t.length() > MAX_LONGITUD_CHAT) {
            t = t.substring(0, MAX_LONGITUD_CHAT);
        }
        return t;
    }
}
