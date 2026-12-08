package cliente;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

import comun.Protocolo;

/**
 * Interfaz grafica Swing moderna para "El pueblo duerme".
 * Implementa {@link IClienteUI} manteniendo toda la logica de red en {@link Listener}
 * y sincronizandose con el hilo de red mediante synchronized/wait/notifyAll y el EDT de Swing.
 */
public class ClienteGUI implements IClienteUI {

	// ---- Paleta de colores (tema oscuro moderno) ----
	private static final Color BG_APP = new Color(15, 23, 42);
	private static final Color BG_CARD = new Color(30, 41, 59);
	private static final Color BG_ELEVATED = new Color(17, 25, 40);
	private static final Color BG_INPUT = new Color(11, 18, 32);
	private static final Color BG_HOVER = new Color(51, 65, 85);
	private static final Color BORDER_SUBTLE = new Color(51, 65, 85);
	private static final Color TEXT_PRIMARY = new Color(241, 245, 249);
	private static final Color TEXT_MUTED = new Color(148, 163, 184);

	private static final Color ACCENT_INDIGO = new Color(99, 102, 241);
	private static final Color ACCENT_INDIGO_HOVER = new Color(79, 70, 229);
	private static final Color ACCENT_EMERALD = new Color(16, 185, 129);
	private static final Color ACCENT_EMERALD_HOVER = new Color(5, 150, 105);
	private static final Color ACCENT_RED = new Color(239, 68, 68);
	private static final Color ACCENT_RED_HOVER = new Color(220, 38, 38);
	private static final Color ACCENT_AMBER = new Color(245, 158, 11);
	private static final Color ACCENT_VIOLET = new Color(168, 85, 247);
	private static final Color ACCENT_CYAN = new Color(6, 182, 212);

	private static final String FONT_FAMILY = elegirFuente();

	private static final String CARD_CONECTAR = "CONECTAR";
	private static final String CARD_MODO = "MODO";
	private static final String CARD_SALAS = "SALAS";
	private static final String CARD_CONFIG_SALA = "CONFIG_SALA";
	private static final String CARD_NICK = "NICK";
	private static final String CARD_JUEGO = "JUEGO";

	private static final Map<String, String> MENSAJES_ERROR = Map.ofEntries(
			Map.entry(Protocolo.ERR_NICK_INVALIDO, "Nick no valido (1-16 caracteres: letras sin tilde, numeros y _)."),
			Map.entry(Protocolo.ERR_NICK_EN_USO, "Ese nick ya esta en uso en la sala."),
			Map.entry(Protocolo.ERR_SALA_LLENA, "La sala esta llena."),
			Map.entry(Protocolo.ERR_PARTIDA_EN_CURSO, "La partida ya esta en curso en esa sala."),
			Map.entry(Protocolo.ERR_NO_ANFITRION, "Solo el anfitrion puede hacer eso."),
			Map.entry(Protocolo.ERR_FALTAN_JUGADORES, "Faltan jugadores para poder empezar la partida."),
			Map.entry(Protocolo.ERR_FUERA_DE_FASE, "No puedes hacer esa accion en esta fase."),
			Map.entry(Protocolo.ERR_NO_PERMITIDO, "Accion no permitida."),
			Map.entry(Protocolo.ERR_JUGADOR_NO_VALIDO, "El jugador indicado no es valido para esa accion."),
			Map.entry(Protocolo.ERR_COMANDO_DESCONOCIDO, "Comando desconocido para el servidor."),
			Map.entry(Protocolo.ERR_NO_UNIDO, "Aun no te has unido a ninguna sala."),
			Map.entry(Protocolo.ERR_SALA_NO_EXISTE, "La sala indicada no existe."),
			Map.entry(Protocolo.ERR_CONFIG_INVALIDA, "Configuracion de sala no valida.")
	);

	// ---- Sincronizacion entre Listener y EDT ----
	private final Object inputLock = new Object();
	private boolean cerrado = false;
	private boolean enJuego = false;

	private boolean esperandoTexto = false;
	private String respuestaTexto = null;

	private boolean esperandoCrearSala = false;
	private Boolean respuestaCrearSala = null;

	private ConfigFormSnapshot configPendiente = null;
	private boolean volverDesdeConfig = false;
	private final Queue<Accion> colaAcciones = new ArrayDeque<>();

	// ---- Estado visual del juego ----
	private String miNick = "";
	private boolean soyAnfitrion = false;
	private String faseActual = "";
	private String miRol = "";
	private boolean estoyVivo = true;
	private boolean yaVotoDia = false;
	private boolean yaActuoNoche = false;
	private boolean brujaUsoMatar = false;
	private boolean brujaUsoSalvar = false;
	private int segundosRestantes = 0;

	private final List<String> jugadoresSala = new ArrayList<>();
	private final Set<String> jugadoresVivos = new LinkedHashSet<>();
	private final Set<String> companerosLobo = new LinkedHashSet<>();
	private final Map<String, String> rolesConocidos = new HashMap<>();
	private List<String> ultimaConfig = List.of("Sala", "6", "1", "1", "1", "1", "0", "30", "60", "20");

	// ---- Componentes Swing ----
	private JFrame frame;
	private CardLayout cardLayout;
	private JPanel cardPanel;

	// Conectar
	private JTextField txtHost;
	private JLabel lblErrorConectar;

	// Modo
	private JLabel lblErrorModo;

	// Salas
	private SalasTableModel modeloSalas;
	private JTable tablaSalas;
	private JLabel lblErrorSalas;
	private JLabel lblSalasVacio;
	private ModernButton btnEntrarSala;

	// Nick
	private JTextField txtNick;
	private JLabel lblErrorNick;
	private ModernButton btnVolverNick;

	// Crear sala
	private ConfigFormPanel panelCrearSala;

	// Juego
	private JLabel lblTituloSala;
	private JLabel lblBadgeFase;
	private JLabel lblTemporizador;
	private JLabel lblBadgeRol;
	private JLabel lblBadgeAnfitrion;
	private ModernButton btnEditarSala;
	private ModernButton btnEmpezar;
	private ModernButton btnSalir;

	private DefaultListModel<String> modeloListaJugadores;
	private JList<String> listaJugadores;
	private JLabel lblPistaAccion;
	private ModernButton btnMatar;
	private ModernButton btnSalvar;
	private ModernButton btnVer;
	private ModernButton btnVotar;
	private ModernButton btnPasar;

	private JLabel lblConfigResumen;
	private JTextPane txtLog;
	private StyledDocument docLog;
	private JTextField txtChat;
	private JLabel lblEstadoChat;
	private ModernButton btnEnviarChat;
	private Timer timerFase;

	public static void main(String[] args) {
		new Listener(new ClienteGUI()).ejecutar();
	}

	public ClienteGUI() {
		try {
			UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
		} catch (Exception ignored) {
		}
		configurarTooltips();
		try {
			if (SwingUtilities.isEventDispatchThread()) {
				inicializarVentana();
			} else {
				SwingUtilities.invokeAndWait(this::inicializarVentana);
			}
		} catch (Exception e) {
			throw new RuntimeException("No se pudo iniciar la interfaz grafica", e);
		}
	}

	private static String elegirFuente() {
		String os = System.getProperty("os.name", "").toLowerCase();
		if (os.contains("win")) {
			return "Segoe UI";
		}
		if (os.contains("mac")) {
			return "Helvetica Neue";
		}
		return Font.SANS_SERIF;
	}

	private static Font fuente(int style, int size) {
		return new Font(FONT_FAMILY, style, size);
	}

	private static void configurarTooltips() {
		UIManager.put("ToolTip.background", BG_ELEVATED);
		UIManager.put("ToolTip.foreground", TEXT_PRIMARY);
		UIManager.put("ToolTip.border", BorderFactory.createLineBorder(BORDER_SUBTLE));
	}

	// =========================================================================
	// Construccion de la UI
	// =========================================================================

	private void inicializarVentana() {
		frame = new JFrame("El Pueblo Duerme");
		frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
		frame.setMinimumSize(new Dimension(960, 640));
		frame.setSize(1080, 720);
		frame.setLocationRelativeTo(null);
		frame.getContentPane().setBackground(BG_APP);

		cardLayout = new CardLayout();
		cardPanel = new JPanel(cardLayout);
		cardPanel.setBackground(BG_APP);

		cardPanel.add(crearCardConectar(), CARD_CONECTAR);
		cardPanel.add(crearCardModo(), CARD_MODO);
		cardPanel.add(crearCardSalas(), CARD_SALAS);
		cardPanel.add(crearCardConfigSala(), CARD_CONFIG_SALA);
		cardPanel.add(crearCardNick(), CARD_NICK);
		cardPanel.add(crearCardJuego(), CARD_JUEGO);

		frame.setContentPane(cardPanel);
		frame.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				cerrarPorUsuario();
			}
		});

		timerFase = new Timer(1000, e -> actualizarTickTemporizador());
		actualizarControlesJuego();
		frame.setVisible(true);
	}

	private JPanel crearCardConectar() {
		JPanel wrapper = crearFondoCentrado();
		RoundedPanel card = crearTarjetaAuth(440);

		MoonEmblem emblem = new MoonEmblem();
		emblem.setAlignmentX(Component.CENTER_ALIGNMENT);
		card.add(emblem);
		card.add(Box.createVerticalStrut(14));

		JLabel titulo = crearTitulo("El Pueblo Duerme", 26);
		titulo.setAlignmentX(Component.CENTER_ALIGNMENT);
		card.add(titulo);
		card.add(Box.createVerticalStrut(6));

		JLabel subtitulo = crearSubtitulo("Conecta al servidor para empezar a jugar");
		subtitulo.setAlignmentX(Component.CENTER_ALIGNMENT);
		card.add(subtitulo);
		card.add(Box.createVerticalStrut(24));

		JLabel lblHost = crearEtiquetaCampo("IP o nombre del servidor");
		card.add(lblHost);
		card.add(Box.createVerticalStrut(6));

		txtHost = crearCampoTexto("127.0.0.1");
		txtHost.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
		txtHost.addActionListener(e -> enviarHost());
		card.add(txtHost);
		card.add(Box.createVerticalStrut(10));

		lblErrorConectar = crearLabelError();
		card.add(lblErrorConectar);
		card.add(Box.createVerticalStrut(14));

		ModernButton btnConectar = new ModernButton("Conectar al servidor", ACCENT_INDIGO, ACCENT_INDIGO_HOVER);
		btnConectar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
		btnConectar.setAlignmentX(Component.CENTER_ALIGNMENT);
		btnConectar.addActionListener(e -> enviarHost());
		card.add(btnConectar);

		wrapper.add(card);
		return wrapper;
	}

	private void enviarHost() {
		String host = txtHost.getText().trim();
		if (host.isEmpty()) {
			lblErrorConectar.setText("Introduce la IP o el nombre del servidor.");
			return;
		}
		lblErrorConectar.setText(" ");
		entregarTexto(host);
	}

	private JPanel crearCardModo() {
		JPanel wrapper = crearFondoCentrado();
		RoundedPanel card = crearTarjetaAuth(520);

		JLabel titulo = crearTitulo("Elige como jugar", 24);
		titulo.setAlignmentX(Component.CENTER_ALIGNMENT);
		card.add(titulo);
		card.add(Box.createVerticalStrut(6));

		JLabel subtitulo = crearSubtitulo("Crea una partida personalizada o unete a una sala abierta");
		subtitulo.setAlignmentX(Component.CENTER_ALIGNMENT);
		card.add(subtitulo);
		card.add(Box.createVerticalStrut(24));

		JPanel opciones = new JPanel(new GridLayout(1, 2, 16, 0));
		opciones.setOpaque(false);
		opciones.setMaximumSize(new Dimension(Integer.MAX_VALUE, 150));

		ModernButton btnCrear = new ModernButton("<html><center><b style='font-size:13px'>Crear sala</b><br><br>"
				+ "<span style='color:#E2E8F0;font-size:10px'>Configura jugadores, roles y tiempos</span></center></html>",
				ACCENT_INDIGO, ACCENT_INDIGO_HOVER);
		btnCrear.setPreferredSize(new Dimension(210, 140));
		btnCrear.addActionListener(e -> entregarCrearSala(true));

		ModernButton btnUnirse = new ModernButton("<html><center><b style='font-size:13px'>Unirse a sala</b><br><br>"
				+ "<span style='color:#E2E8F0;font-size:10px'>Explora las salas disponibles</span></center></html>",
				new Color(51, 65, 85), new Color(71, 85, 105));
		btnUnirse.setPreferredSize(new Dimension(210, 140));
		btnUnirse.addActionListener(e -> entregarCrearSala(false));

		opciones.add(btnCrear);
		opciones.add(btnUnirse);
		card.add(opciones);
		card.add(Box.createVerticalStrut(12));

		lblErrorModo = crearLabelError();
		card.add(lblErrorModo);
		card.add(Box.createVerticalStrut(6));

		ModernButton btnSalirModo = new ModernButton("Desconectar y salir", new Color(71, 85, 105), new Color(100, 116, 139));
		btnSalirModo.setMaximumSize(new Dimension(200, 36));
		btnSalirModo.setAlignmentX(Component.CENTER_ALIGNMENT);
		btnSalirModo.addActionListener(e -> entregarCrearSala(null));
		card.add(btnSalirModo);

		wrapper.add(card);
		return wrapper;
	}

	private JPanel crearCardSalas() {
		JPanel wrapper = crearFondoCentrado();
		RoundedPanel card = new RoundedPanel(20, BG_CARD, BORDER_SUBTLE);
		card.setLayout(new BorderLayout(0, 16));
		card.setBorder(new EmptyBorder(26, 28, 26, 28));
		card.setPreferredSize(new Dimension(720, 480));

		JPanel header = new JPanel(new BorderLayout(12, 0));
		header.setOpaque(false);

		JPanel textos = new JPanel();
		textos.setOpaque(false);
		textos.setLayout(new BoxLayout(textos, BoxLayout.Y_AXIS));
		textos.add(crearTitulo("Salas disponibles", 22));
		textos.add(Box.createVerticalStrut(4));
		textos.add(crearSubtitulo("Selecciona una sala en espera para entrar o actualiza el listado"));
		header.add(textos, BorderLayout.CENTER);

		ModernButton btnActualizar = new ModernButton("Actualizar", new Color(51, 65, 85), new Color(71, 85, 105));
		btnActualizar.setPreferredSize(new Dimension(120, 38));
		btnActualizar.addActionListener(e -> {
			lblErrorSalas.setText(" ");
			entregarTexto("");
		});
		header.add(btnActualizar, BorderLayout.EAST);

		card.add(header, BorderLayout.NORTH);

		modeloSalas = new SalasTableModel();
		tablaSalas = new JTable(modeloSalas);
		tablaSalas.setBackground(BG_ELEVATED);
		tablaSalas.setForeground(TEXT_PRIMARY);
		tablaSalas.setSelectionBackground(new Color(55, 48, 163));
		tablaSalas.setSelectionForeground(TEXT_PRIMARY);
		tablaSalas.setGridColor(BORDER_SUBTLE);
		tablaSalas.setRowHeight(38);
		tablaSalas.setFont(fuente(Font.PLAIN, 13));
		tablaSalas.setShowVerticalLines(false);
		tablaSalas.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		tablaSalas.setFillsViewportHeight(true);

		JTableHeader th = tablaSalas.getTableHeader();
		th.setBackground(BG_INPUT);
		th.setForeground(TEXT_MUTED);
		th.setFont(fuente(Font.BOLD, 12));
		th.setPreferredSize(new Dimension(0, 36));
		th.setReorderingAllowed(false);

		DefaultTableCellRenderer cellRenderer = new DefaultTableCellRenderer() {
			@Override
			public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
					boolean hasFocus, int row, int column) {
				JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
				lbl.setBorder(new EmptyBorder(0, 10, 0, 10));
				if (!isSelected) {
					lbl.setBackground(row % 2 == 0 ? BG_ELEVATED : new Color(22, 32, 50));
					lbl.setForeground(TEXT_PRIMARY);
					if (column == 3) {
						String estado = String.valueOf(value);
						lbl.setForeground(Protocolo.ESTADO_ESPERANDO.equals(estado) ? ACCENT_EMERALD : ACCENT_AMBER);
						lbl.setFont(fuente(Font.BOLD, 12));
					}
				}
				return lbl;
			}
		};
		for (int i = 0; i < 4; i++) {
			tablaSalas.getColumnModel().getColumn(i).setCellRenderer(cellRenderer);
		}
		tablaSalas.getColumnModel().getColumn(0).setPreferredWidth(60);
		tablaSalas.getColumnModel().getColumn(1).setPreferredWidth(300);
		tablaSalas.getColumnModel().getColumn(2).setPreferredWidth(110);
		tablaSalas.getColumnModel().getColumn(3).setPreferredWidth(130);

		tablaSalas.getSelectionModel().addListSelectionListener(e -> {
			if (!e.getValueIsAdjusting()) {
				btnEntrarSala.setEnabled(tablaSalas.getSelectedRow() >= 0);
			}
		});
		tablaSalas.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2 && tablaSalas.getSelectedRow() >= 0) {
					entrarSalaSeleccionada();
				}
			}
		});

		JScrollPane scroll = new JScrollPane(tablaSalas);
		scroll.setBorder(BorderFactory.createLineBorder(BORDER_SUBTLE));
		scroll.getViewport().setBackground(BG_ELEVATED);

		lblSalasVacio = new JLabel("No hay salas abiertas ahora mismo. Pulsa Actualizar o Volver para crear una.", SwingConstants.CENTER);
		lblSalasVacio.setFont(fuente(Font.PLAIN, 13));
		lblSalasVacio.setForeground(TEXT_MUTED);
		lblSalasVacio.setVisible(false);

		JPanel centroSalas = new JPanel(new BorderLayout(0, 8));
		centroSalas.setOpaque(false);
		centroSalas.add(scroll, BorderLayout.CENTER);
		centroSalas.add(lblSalasVacio, BorderLayout.SOUTH);
		card.add(centroSalas, BorderLayout.CENTER);

		JPanel footer = new JPanel(new BorderLayout(12, 0));
		footer.setOpaque(false);

		ModernButton btnVolverSalas = new ModernButton("← Volver", new Color(51, 65, 85), new Color(71, 85, 105));
		btnVolverSalas.setPreferredSize(new Dimension(120, 42));
		btnVolverSalas.addActionListener(e -> {
			lblErrorSalas.setText(" ");
			entregarTexto(IClienteUI.VOLVER);
		});
		footer.add(btnVolverSalas, BorderLayout.WEST);

		lblErrorSalas = crearLabelError();
		lblErrorSalas.setHorizontalAlignment(SwingConstants.CENTER);
		footer.add(lblErrorSalas, BorderLayout.CENTER);

		btnEntrarSala = new ModernButton("Entrar en la sala", ACCENT_INDIGO, ACCENT_INDIGO_HOVER);
		btnEntrarSala.setPreferredSize(new Dimension(170, 42));
		btnEntrarSala.setEnabled(false);
		btnEntrarSala.addActionListener(e -> entrarSalaSeleccionada());
		footer.add(btnEntrarSala, BorderLayout.EAST);

		card.add(footer, BorderLayout.SOUTH);
		wrapper.add(card);
		return wrapper;
	}

	private void entrarSalaSeleccionada() {
		int fila = tablaSalas.getSelectedRow();
		if (fila >= 0) {
			lblErrorSalas.setText(" ");
			entregarTexto(modeloSalas.getIdAt(fila));
		}
	}

	private JPanel crearCardConfigSala() {
		JPanel wrapper = crearFondoCentrado();
		RoundedPanel card = new RoundedPanel(20, BG_CARD, BORDER_SUBTLE);
		card.setLayout(new BorderLayout(0, 16));
		card.setBorder(new EmptyBorder(26, 28, 26, 28));
		card.setPreferredSize(new Dimension(560, 540));

		JPanel header = new JPanel();
		header.setOpaque(false);
		header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
		header.add(crearTitulo("Crear nueva sala", 22));
		header.add(Box.createVerticalStrut(4));
		header.add(crearSubtitulo("Personaliza los roles, el aforo y la duracion de las fases"));
		card.add(header, BorderLayout.NORTH);

		panelCrearSala = new ConfigFormPanel(ultimaConfig);
		card.add(panelCrearSala, BorderLayout.CENTER);

		JPanel pieCrear = new JPanel(new BorderLayout(12, 0));
		pieCrear.setOpaque(false);

		ModernButton btnVolverCrear = new ModernButton("← Volver", new Color(51, 65, 85), new Color(71, 85, 105));
		btnVolverCrear.setPreferredSize(new Dimension(120, 44));
		btnVolverCrear.addActionListener(e -> entregarConfigVolver());
		pieCrear.add(btnVolverCrear, BorderLayout.WEST);

		ModernButton btnCrear = new ModernButton("Crear sala y continuar", ACCENT_INDIGO, ACCENT_INDIGO_HOVER);
		btnCrear.setPreferredSize(new Dimension(0, 44));
		btnCrear.addActionListener(e -> {
			ConfigFormSnapshot snap = panelCrearSala.construirSnapshot();
			if (snap != null) {
				entregarConfigForm(snap);
			}
		});
		pieCrear.add(btnCrear, BorderLayout.CENTER);

		card.add(pieCrear, BorderLayout.SOUTH);

		wrapper.add(card);
		return wrapper;
	}

	private JPanel crearCardNick() {
		JPanel wrapper = crearFondoCentrado();
		RoundedPanel card = crearTarjetaAuth(430);

		JLabel titulo = crearTitulo("Elige tu nick", 24);
		titulo.setAlignmentX(Component.CENTER_ALIGNMENT);
		card.add(titulo);
		card.add(Box.createVerticalStrut(6));

		JLabel subtitulo = crearSubtitulo("1-16 caracteres: letras sin tilde, numeros y _");
		subtitulo.setAlignmentX(Component.CENTER_ALIGNMENT);
		card.add(subtitulo);
		card.add(Box.createVerticalStrut(22));

		card.add(crearEtiquetaCampo("Tu nombre en la partida"));
		card.add(Box.createVerticalStrut(6));

		txtNick = crearCampoTexto("");
		txtNick.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
		txtNick.addActionListener(e -> enviarNick());
		card.add(txtNick);
		card.add(Box.createVerticalStrut(10));

		lblErrorNick = crearLabelError();
		card.add(lblErrorNick);
		card.add(Box.createVerticalStrut(14));

		JPanel botonesNick = new JPanel(new BorderLayout(10, 0));
		botonesNick.setOpaque(false);
		botonesNick.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));

		btnVolverNick = new ModernButton("← Volver", new Color(51, 65, 85), new Color(71, 85, 105));
		btnVolverNick.setPreferredSize(new Dimension(115, 44));
		btnVolverNick.addActionListener(e -> {
			lblErrorNick.setText(" ");
			entregarTexto(IClienteUI.VOLVER);
		});
		botonesNick.add(btnVolverNick, BorderLayout.WEST);

		ModernButton btnEntrar = new ModernButton("Entrar a la sala", ACCENT_EMERALD, ACCENT_EMERALD_HOVER);
		btnEntrar.setPreferredSize(new Dimension(0, 44));
		btnEntrar.addActionListener(e -> enviarNick());
		botonesNick.add(btnEntrar, BorderLayout.CENTER);

		card.add(botonesNick);

		wrapper.add(card);
		return wrapper;
	}

	private void enviarNick() {
		String nick = txtNick.getText().trim();
		if (!Protocolo.nickValido(nick)) {
			lblErrorNick.setText("Nick no valido (1-16: letras sin tilde, numeros y _).");
			return;
		}
		lblErrorNick.setText(" ");
		entregarTexto(nick);
	}

	private JPanel crearCardJuego() {
		JPanel root = new JPanel(new BorderLayout(14, 14));
		root.setBackground(BG_APP);
		root.setBorder(new EmptyBorder(14, 16, 16, 16));

		// ---- Barra superior ----
		RoundedPanel header = new RoundedPanel(16, BG_CARD, BORDER_SUBTLE);
		header.setLayout(new BorderLayout(12, 0));
		header.setBorder(new EmptyBorder(12, 16, 12, 16));

		JPanel izquierdaHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
		izquierdaHeader.setOpaque(false);

		lblTituloSala = new JLabel("Sala");
		lblTituloSala.setFont(fuente(Font.BOLD, 17));
		lblTituloSala.setForeground(TEXT_PRIMARY);
		izquierdaHeader.add(lblTituloSala);

		lblBadgeFase = crearBadge("LOBBY", new Color(71, 85, 105));
		izquierdaHeader.add(lblBadgeFase);

		lblTemporizador = crearBadge("--", BG_ELEVATED);
		lblTemporizador.setVisible(false);
		izquierdaHeader.add(lblTemporizador);

		lblBadgeRol = crearBadge("Sin rol", BG_ELEVATED);
		izquierdaHeader.add(lblBadgeRol);

		lblBadgeAnfitrion = crearBadge("Anfitrion", ACCENT_AMBER);
		lblBadgeAnfitrion.setVisible(false);
		izquierdaHeader.add(lblBadgeAnfitrion);

		header.add(izquierdaHeader, BorderLayout.CENTER);

		JPanel botonesHeader = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		botonesHeader.setOpaque(false);

		btnEditarSala = new ModernButton("Editar sala", new Color(51, 65, 85), new Color(71, 85, 105));
		btnEditarSala.setPreferredSize(new Dimension(112, 34));
		btnEditarSala.addActionListener(e -> encolarAccion(new Accion(Accion.Tipo.EDITAR)));
		botonesHeader.add(btnEditarSala);

		btnEmpezar = new ModernButton("Empezar", ACCENT_EMERALD, ACCENT_EMERALD_HOVER);
		btnEmpezar.setPreferredSize(new Dimension(108, 34));
		btnEmpezar.addActionListener(e -> encolarAccion(new Accion(Accion.Tipo.EMPEZAR)));
		botonesHeader.add(btnEmpezar);

		btnSalir = new ModernButton("Salir", ACCENT_RED, ACCENT_RED_HOVER);
		btnSalir.setPreferredSize(new Dimension(84, 34));
		btnSalir.addActionListener(e -> encolarAccion(new Accion(Accion.Tipo.SALIR_SALA)));
		botonesHeader.add(btnSalir);

		header.add(botonesHeader, BorderLayout.EAST);
		root.add(header, BorderLayout.NORTH);

		// ---- Panel izquierdo: jugadores y acciones ----
		RoundedPanel panelIzq = new RoundedPanel(16, BG_CARD, BORDER_SUBTLE);
		panelIzq.setLayout(new BorderLayout(0, 10));
		panelIzq.setBorder(new EmptyBorder(14, 14, 14, 14));
		panelIzq.setPreferredSize(new Dimension(280, 0));

		JLabel lblJugadores = new JLabel("Jugadores");
		lblJugadores.setFont(fuente(Font.BOLD, 15));
		lblJugadores.setForeground(TEXT_PRIMARY);
		panelIzq.add(lblJugadores, BorderLayout.NORTH);

		modeloListaJugadores = new DefaultListModel<>();
		listaJugadores = new JList<>(modeloListaJugadores);
		listaJugadores.setBackground(BG_ELEVATED);
		listaJugadores.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		listaJugadores.setCellRenderer(new JugadorCellRenderer());
		listaJugadores.setFixedCellHeight(38);
		listaJugadores.addListSelectionListener(e -> {
			if (!e.getValueIsAdjusting()) {
				actualizarControlesJuego();
			}
		});

		JScrollPane scrollJugadores = new JScrollPane(listaJugadores);
		scrollJugadores.setBorder(BorderFactory.createLineBorder(BORDER_SUBTLE));
		scrollJugadores.getViewport().setBackground(BG_ELEVATED);
		panelIzq.add(scrollJugadores, BorderLayout.CENTER);

		JPanel panelAcciones = new JPanel();
		panelAcciones.setOpaque(false);
		panelAcciones.setLayout(new BoxLayout(panelAcciones, BoxLayout.Y_AXIS));

		lblPistaAccion = new JLabel("Esperando a que empiece la partida...");
		lblPistaAccion.setFont(fuente(Font.PLAIN, 12));
		lblPistaAccion.setForeground(TEXT_MUTED);
		lblPistaAccion.setAlignmentX(Component.LEFT_ALIGNMENT);
		panelAcciones.add(lblPistaAccion);
		panelAcciones.add(Box.createVerticalStrut(8));

		JPanel gridAcciones = new JPanel(new GridLayout(0, 2, 8, 8));
		gridAcciones.setOpaque(false);
		gridAcciones.setAlignmentX(Component.LEFT_ALIGNMENT);

		btnMatar = crearBotonAccion("Matar", ACCENT_RED, ACCENT_RED_HOVER, Accion.Tipo.MATAR, true);
		btnSalvar = crearBotonAccion("Salvar", ACCENT_EMERALD, ACCENT_EMERALD_HOVER, Accion.Tipo.SALVAR, true);
		btnVer = crearBotonAccion("Ver rol", ACCENT_CYAN, new Color(8, 145, 178), Accion.Tipo.VER, true);
		btnVotar = crearBotonAccion("Votar", ACCENT_AMBER, new Color(217, 119, 6), Accion.Tipo.VOTAR, true);
		btnPasar = crearBotonAccion("Pasar voto", new Color(71, 85, 105), new Color(100, 116, 139), Accion.Tipo.PASAR, false);

		gridAcciones.add(btnMatar);
		gridAcciones.add(btnSalvar);
		gridAcciones.add(btnVer);
		gridAcciones.add(btnVotar);
		gridAcciones.add(btnPasar);
		panelAcciones.add(gridAcciones);
		panelAcciones.add(Box.createVerticalStrut(10));

		lblConfigResumen = new JLabel("<html><span style='color:#94A3B8'>Reglas cargando...</span></html>");
		lblConfigResumen.setFont(fuente(Font.PLAIN, 11));
		lblConfigResumen.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createLineBorder(BORDER_SUBTLE),
				new EmptyBorder(8, 10, 8, 10)));
		lblConfigResumen.setOpaque(true);
		lblConfigResumen.setBackground(BG_ELEVATED);
		lblConfigResumen.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));
		lblConfigResumen.setAlignmentX(Component.LEFT_ALIGNMENT);
		panelAcciones.add(lblConfigResumen);

		panelIzq.add(panelAcciones, BorderLayout.SOUTH);
		root.add(panelIzq, BorderLayout.WEST);

		// ---- Panel central: cronica + chat ----
		RoundedPanel panelCentro = new RoundedPanel(16, BG_CARD, BORDER_SUBTLE);
		panelCentro.setLayout(new BorderLayout(0, 10));
		panelCentro.setBorder(new EmptyBorder(14, 14, 14, 14));

		JPanel cabeceraChat = new JPanel(new BorderLayout());
		cabeceraChat.setOpaque(false);
		JLabel lblCronica = new JLabel("Cronica y Chat");
		lblCronica.setFont(fuente(Font.BOLD, 15));
		lblCronica.setForeground(TEXT_PRIMARY);
		cabeceraChat.add(lblCronica, BorderLayout.WEST);

		lblEstadoChat = new JLabel("Canal: Sala");
		lblEstadoChat.setFont(fuente(Font.BOLD, 12));
		lblEstadoChat.setForeground(ACCENT_EMERALD);
		cabeceraChat.add(lblEstadoChat, BorderLayout.EAST);
		panelCentro.add(cabeceraChat, BorderLayout.NORTH);

		txtLog = new JTextPane();
		txtLog.setEditable(false);
		txtLog.setBackground(BG_ELEVATED);
		txtLog.setForeground(TEXT_PRIMARY);
		txtLog.setFont(fuente(Font.PLAIN, 13));
		txtLog.setBorder(new EmptyBorder(10, 12, 10, 12));
		docLog = txtLog.getStyledDocument();

		JScrollPane scrollLog = new JScrollPane(txtLog);
		scrollLog.setBorder(BorderFactory.createLineBorder(BORDER_SUBTLE));
		scrollLog.getViewport().setBackground(BG_ELEVATED);
		panelCentro.add(scrollLog, BorderLayout.CENTER);

		JPanel barraChat = new JPanel(new BorderLayout(10, 0));
		barraChat.setOpaque(false);

		txtChat = crearCampoTexto("");
		txtChat.setPreferredSize(new Dimension(0, 42));
		txtChat.addActionListener(e -> enviarTextoChat());
		barraChat.add(txtChat, BorderLayout.CENTER);

		btnEnviarChat = new ModernButton("Enviar", ACCENT_INDIGO, ACCENT_INDIGO_HOVER);
		btnEnviarChat.setPreferredSize(new Dimension(110, 42));
		btnEnviarChat.addActionListener(e -> enviarTextoChat());
		barraChat.add(btnEnviarChat, BorderLayout.EAST);

		panelCentro.add(barraChat, BorderLayout.SOUTH);
		root.add(panelCentro, BorderLayout.CENTER);

		return root;
	}

	private ModernButton crearBotonAccion(String texto, Color bg, Color hover, Accion.Tipo tipo, boolean requiereObjetivo) {
		ModernButton btn = new ModernButton(texto, bg, hover);
		btn.setPreferredSize(new Dimension(115, 34));
		btn.addActionListener(e -> {
			if (!requiereObjetivo) {
				encolarAccion(new Accion(tipo));
				return;
			}
			String objetivo = listaJugadores.getSelectedValue();
			if (objetivo != null) {
				encolarAccion(new Accion(tipo, objetivo));
			}
		});
		return btn;
	}

	private void enviarTextoChat() {
		String texto = txtChat.getText().trim();
		if (texto.isEmpty()) {
			return;
		}
		txtChat.setText("");
		if (!texto.startsWith("/")) {
			encolarAccion(new Accion(Accion.Tipo.CHAT, texto));
			return;
		}
		String[] partes = texto.split("\\s+", 2);
		String arg = partes.length > 1 ? partes[1].trim() : "";
		switch (partes[0].toLowerCase()) {
		case "/empezar": encolarAccion(new Accion(Accion.Tipo.EMPEZAR)); break;
		case "/editar":  encolarAccion(new Accion(Accion.Tipo.EDITAR)); break;
		case "/votar":   encolarAccion(new Accion(Accion.Tipo.VOTAR, arg)); break;
		case "/pasar":   encolarAccion(new Accion(Accion.Tipo.PASAR)); break;
		case "/matar":   encolarAccion(new Accion(Accion.Tipo.MATAR, arg)); break;
		case "/salvar":  encolarAccion(new Accion(Accion.Tipo.SALVAR, arg)); break;
		case "/ver":     encolarAccion(new Accion(Accion.Tipo.VER, arg)); break;
		case "/salir":   encolarAccion(new Accion(Accion.Tipo.SALIR_SALA)); break;
		default:
			agregarLog("[Sistema] ", TEXT_MUTED, true, "Comando desconocido. Usa los botones o /empezar, /editar, /votar, /pasar, /matar, /salvar, /ver, /salir.", TEXT_MUTED);
		}
	}

	// =========================================================================
	// Entrada bloqueante de IClienteUI (llamada desde el hilo de Listener)
	// =========================================================================

	@Override
	public String pedirServidor() {
		SwingUtilities.invokeLater(() -> {
			cardLayout.show(cardPanel, CARD_CONECTAR);
			txtHost.requestFocusInWindow();
		});
		return esperarTexto();
	}

	@Override
	public Boolean crearSala() {
		SwingUtilities.invokeLater(() -> {
			lblErrorModo.setText(" ");
			cardLayout.show(cardPanel, CARD_MODO);
		});
		synchronized (inputLock) {
			if (cerrado) {
				return null;
			}
			respuestaCrearSala = null;
			esperandoCrearSala = true;
			while (esperandoCrearSala && !cerrado) {
				try {
					inputLock.wait();
				} catch (InterruptedException e) {
					return null;
				}
			}
			return cerrado ? null : respuestaCrearSala;
		}
	}

	@Override
	public void mostrarSalas(List<String> salas) {
		SwingUtilities.invokeLater(() -> {
			modeloSalas.actualizar(salas);
			btnEntrarSala.setEnabled(false);
			lblSalasVacio.setVisible(salas.isEmpty());
		});
	}

	@Override
	public String pedirIdSala() {
		SwingUtilities.invokeLater(() -> cardLayout.show(cardPanel, CARD_SALAS));
		return esperarTexto();
	}

	@Override
	public String pedirNombreSala() {
		synchronized (inputLock) {
			if (cerrado) {
				return null;
			}
			configPendiente = null;
			volverDesdeConfig = false;
		}
		if (enJuego) {
			final ConfigFormSnapshot[] resultado = new ConfigFormSnapshot[1];
			try {
				SwingUtilities.invokeAndWait(() -> resultado[0] = mostrarDialogoEditarSala());
			} catch (Exception e) {
				return null;
			}
			synchronized (inputLock) {
				configPendiente = resultado[0];
				return configPendiente == null ? null : configPendiente.nombre;
			}
		}

		SwingUtilities.invokeLater(() -> {
			panelCrearSala.cargarDesdeConfig(ultimaConfig);
			cardLayout.show(cardPanel, CARD_CONFIG_SALA);
		});
		synchronized (inputLock) {
			while (configPendiente == null && !volverDesdeConfig && !cerrado) {
				try {
					inputLock.wait();
				} catch (InterruptedException e) {
					return null;
				}
			}
			if (cerrado) {
				return null;
			}
			if (volverDesdeConfig) {
				volverDesdeConfig = false;
				return IClienteUI.VOLVER;
			}
			return configPendiente == null ? null : configPendiente.nombre;
		}
	}

	@Override
	public int pedirNumeroMaximo(int min, int max) {
		synchronized (inputLock) {
			return configPendiente == null ? Integer.MIN_VALUE : configPendiente.max;
		}
	}

	@Override
	public int pedirNumeroLobos(int max) {
		synchronized (inputLock) {
			return configPendiente == null ? Integer.MIN_VALUE : configPendiente.lobos;
		}
	}

	@Override
	public int pedirNumeroBrujas(int max) {
		synchronized (inputLock) {
			return configPendiente == null ? Integer.MIN_VALUE : configPendiente.brujas;
		}
	}

	@Override
	public int pedirNumeroVidentes(int max) {
		synchronized (inputLock) {
			return configPendiente == null ? Integer.MIN_VALUE : configPendiente.videntes;
		}
	}

	@Override
	public List<String> pedirOpcionesAvanzadas() {
		synchronized (inputLock) {
			return configPendiente == null ? null : configPendiente.avanzadas;
		}
	}

	@Override
	public String pedirNick(boolean puedeVolver) {
		SwingUtilities.invokeLater(() -> {
			btnVolverNick.setVisible(puedeVolver);
			cardLayout.show(cardPanel, CARD_NICK);
			txtNick.requestFocusInWindow();
		});
		return esperarTexto();
	}

	@Override
	public Accion leerAccion() {
		synchronized (inputLock) {
			while (colaAcciones.isEmpty() && !cerrado) {
				try {
					inputLock.wait();
				} catch (InterruptedException e) {
					return null;
				}
			}
			if (cerrado && colaAcciones.isEmpty()) {
				return null;
			}
			return colaAcciones.poll();
		}
	}

	// =========================================================================
	// Salida de IClienteUI (llamada desde el hilo lector de ClienteConexion)
	// =========================================================================

	@Override
	public void mostrarAviso(String texto) {
		SwingUtilities.invokeLater(() -> {
			if (!enJuego) {
				lblErrorConectar.setText(texto);
				lblErrorNick.setText(texto);
				lblErrorSalas.setText(texto);
			} else {
				agregarLog("[Aviso] ", ACCENT_AMBER, true, texto, TEXT_PRIMARY);
			}
		});
	}

	@Override
	public void mostrarBienvenida(String nick, boolean anfitrion) {
		SwingUtilities.invokeLater(() -> {
			enJuego = true;
			miNick = nick;
			soyAnfitrion = anfitrion;
			faseActual = "";
			miRol = "";
			estoyVivo = true;
			cardLayout.show(cardPanel, CARD_JUEGO);
			lblBadgeAnfitrion.setVisible(anfitrion);
			actualizarControlesJuego();
			agregarLog("[Sala] ", ACCENT_EMERALD, true,
					"Conectado como " + nick + (anfitrion ? " (Anfitrion)." : "."), TEXT_PRIMARY);
		});
	}

	@Override
	public void mostrarConfig(List<String> config) {
		if (config.size() < 10) {
			return;
		}
		SwingUtilities.invokeLater(() -> {
			ultimaConfig = new ArrayList<>(config);
			lblTituloSala.setText(config.get(0));
			String rev = "1".equals(config.get(5)) ? "Si" : "No";
			String pub = "1".equals(config.get(6)) ? "Si" : "No";
			lblConfigResumen.setText("<html><span style='color:#E2E8F0'><b>Aforo max:</b> " + config.get(1)
					+ " &nbsp;|&nbsp; <b>Roles:</b> " + config.get(2) + "L / " + config.get(3) + "B / " + config.get(4) + "V"
					+ "<br><b>Revelar rol:</b> " + rev + " &nbsp;|&nbsp; <b>Voto pub:</b> " + pub
					+ "<br><b>Fases:</b> " + config.get(7) + "s / " + config.get(8) + "s / " + config.get(9) + "s</span></html>");
			agregarLog("[Config] ", ACCENT_CYAN, true,
					"Sala \"" + config.get(0) + "\" | Max: " + config.get(1)
							+ " | Lobos: " + config.get(2) + ", Brujas: " + config.get(3) + ", Videntes: " + config.get(4)
							+ " | Revelar rol: " + rev + " | Voto publico: " + pub,
					TEXT_MUTED);
		});
	}

	@Override
	public void cambioAnfitrion(String nuevoAnfitrion, boolean eresTu) {
		SwingUtilities.invokeLater(() -> {
			soyAnfitrion = eresTu;
			lblBadgeAnfitrion.setVisible(eresTu);
			actualizarControlesJuego();
			agregarLog("[Anfitrion] ", ACCENT_AMBER, true,
					"Nuevo anfitrion: " + nuevoAnfitrion + (eresTu ? " (tu)." : "."), TEXT_PRIMARY);
		});
	}

	@Override
	public void mostrarSala(List<String> jugadores) {
		SwingUtilities.invokeLater(() -> {
			jugadoresSala.clear();
			jugadoresSala.addAll(jugadores);
			if (faseActual.isEmpty()) {
				jugadoresVivos.clear();
				jugadoresVivos.addAll(jugadores);
			}
			refrescarListaJugadores();
			actualizarControlesJuego();
			agregarLog("[Sala] ", ACCENT_INDIGO, true, "Jugadores en sala: " + jugadores, TEXT_MUTED);
		});
	}

	@Override
	public void jugadorEntro(String nick) {
		SwingUtilities.invokeLater(() -> {
			if (!jugadoresSala.contains(nick)) {
				jugadoresSala.add(nick);
			}
			if (faseActual.isEmpty()) {
				jugadoresVivos.add(nick);
			}
			refrescarListaJugadores();
			agregarLog("-> ", ACCENT_EMERALD, true, nick + " ha entrado en la sala.", TEXT_MUTED);
		});
	}

	@Override
	public void jugadorSalio(String nick) {
		SwingUtilities.invokeLater(() -> {
			jugadoresSala.remove(nick);
			if (faseActual.isEmpty()) {
				jugadoresVivos.remove(nick);
			}
			refrescarListaJugadores();
			agregarLog("<- ", ACCENT_RED, true, nick + " ha salido de la sala.", TEXT_MUTED);
		});
	}

	@Override
	public void mostrarRol(String rol, List<String> companeros) {
		SwingUtilities.invokeLater(() -> {
			miRol = rol;
			estoyVivo = true;
			yaVotoDia = false;
			yaActuoNoche = false;
			brujaUsoMatar = false;
			brujaUsoSalvar = false;
			companerosLobo.clear();
			companerosLobo.addAll(companeros);
			rolesConocidos.clear();
			rolesConocidos.put(miNick, rol);
			for (String c : companeros) {
				rolesConocidos.put(c, Protocolo.ROL_LOBO);
			}
			refrescarListaJugadores();
			actualizarBadgeRol();
			actualizarControlesJuego();
			agregarLog("=== TU ROL: ", colorPorRol(rol), true,
					rol + (Protocolo.ROL_LOBO.equals(rol) && !companeros.isEmpty() ? " (Companeros: " + companeros + ")" : "") + " ===",
					TEXT_PRIMARY);
		});
	}

	@Override
	public void cambioFase(String fase, int segundos) {
		SwingUtilities.invokeLater(() -> {
			faseActual = fase;
			if (Protocolo.FASE_NOCHE.equals(fase)) {
				yaActuoNoche = false;
			}
			if (Protocolo.FASE_VOTACION.equals(fase)) {
				yaVotoDia = false;
			}
			iniciarTemporizador(segundos);
			actualizarBadgeFase();
			actualizarControlesJuego();
			agregarLog("\n##### " + fase + (segundos > 0 ? " (" + segundos + "s)" : "") + " #####",
					colorPorFase(fase), true, "", TEXT_PRIMARY);
		});
	}

	@Override
	public void mostrarVivos(List<String> vivos) {
		SwingUtilities.invokeLater(() -> {
			jugadoresVivos.clear();
			jugadoresVivos.addAll(vivos);
			estoyVivo = vivos.contains(miNick);
			refrescarListaJugadores();
			actualizarBadgeRol();
			actualizarControlesJuego();
		});
	}

	@Override
	public void mostrarVoto(String votante, String elegido) {
		SwingUtilities.invokeLater(() -> {
			if (elegido == null || elegido.isEmpty()) {
				agregarLog("[Voto] ", ACCENT_AMBER, true, votante + " ha pasado.", TEXT_PRIMARY);
			} else {
				agregarLog("[Voto] ", ACCENT_AMBER, true, votante + " ha votado a " + elegido + ".", TEXT_PRIMARY);
			}
		});
	}

	@Override
	public void mostrarChat(String canal, String autor, String texto) {
		SwingUtilities.invokeLater(() -> {
			String prefijo = "";
			Color colorAutor = ACCENT_CYAN;
			if (Protocolo.CANAL_LOBOS.equals(canal)) {
				prefijo = "[LOBOS] ";
				colorAutor = ACCENT_RED;
			} else if (Protocolo.CANAL_MUERTOS.equals(canal)) {
				prefijo = "[MUERTOS] ";
				colorAutor = ACCENT_VIOLET;
			}
			agregarLog(prefijo + autor + ": ", colorAutor, true, texto, TEXT_PRIMARY);
		});
	}

	@Override
	public void jugadorMuerto(String nick, String causa, String rol) {
		SwingUtilities.invokeLater(() -> {
			jugadoresVivos.remove(nick);
			if (nick.equals(miNick)) {
				estoyVivo = false;
			}
			if (rol != null && !rol.isEmpty()) {
				rolesConocidos.put(nick, rol);
			}
			refrescarListaJugadores();
			actualizarBadgeRol();
			actualizarControlesJuego();
			String detalle = (rol != null && !rol.isEmpty()) ? " Era " + rol + "." : "";
			agregarLog("[Muerte] ", ACCENT_RED, true, nick + " ha muerto (" + causa + ")." + detalle, TEXT_PRIMARY);
		});
	}

	@Override
	public void sinMuerte(String causa) {
		SwingUtilities.invokeLater(() -> {
			String msg = Protocolo.CAUSA_NOCHE.equals(causa) ? "Nadie ha muerto esta noche." : "No hubo linchamiento.";
			agregarLog("[Resumen] ", ACCENT_EMERALD, true, msg, TEXT_PRIMARY);
		});
	}

	@Override
	public void mostrarVision(String nick, String rol) {
		SwingUtilities.invokeLater(() -> {
			rolesConocidos.put(nick, rol);
			refrescarListaJugadores();
			agregarLog("[Vision] ", ACCENT_CYAN, true, nick + " es " + rol + ".", TEXT_PRIMARY);
		});
	}

	@Override
	public void mostrarInfo(String texto) {
		SwingUtilities.invokeLater(() -> agregarLog("[Info] ", ACCENT_CYAN, true, texto, TEXT_PRIMARY));
	}

	@Override
	public void mostrarError(String codigo, String texto) {
		String desc = MENSAJES_ERROR.getOrDefault(codigo, codigo);
		String finalMsg = (texto != null && !texto.isEmpty()) ? desc + " (" + texto + ")" : desc;
		SwingUtilities.invokeLater(() -> {
			if (!enJuego) {
				lblErrorNick.setText(finalMsg);
				lblErrorSalas.setText(finalMsg);
				lblErrorModo.setText(finalMsg);
			} else {
				agregarLog("[Error] ", ACCENT_RED, true, finalMsg, TEXT_PRIMARY);
			}
		});
	}

	@Override
	public void finPartida(String ganador, List<String> roles) {
		SwingUtilities.invokeLater(() -> {
			timerFase.stop();
			lblTemporizador.setVisible(false);
			faseActual = "";
			miRol = "";
			estoyVivo = true;
			yaVotoDia = false;
			yaActuoNoche = false;
			brujaUsoMatar = false;
			brujaUsoSalvar = false;
			companerosLobo.clear();
			rolesConocidos.clear();
			jugadoresVivos.clear();
			jugadoresVivos.addAll(jugadoresSala);

			actualizarBadgeFase();
			actualizarBadgeRol();
			refrescarListaJugadores();
			actualizarControlesJuego();

			Color c = Protocolo.GANA_PUEBLO.equals(ganador) ? ACCENT_EMERALD : ACCENT_RED;
			agregarLog("\n=== FIN DE PARTIDA: GANAN " + ganador + " ===", c, true, "\nRoles: " + roles, TEXT_PRIMARY);
		});
	}

	@Override
	public void desconectado(String motivo) {
		SwingUtilities.invokeLater(() -> {
			if (timerFase != null) {
				timerFase.stop();
			}
			JOptionPane.showMessageDialog(frame, motivo, "Conexion cerrada", JOptionPane.INFORMATION_MESSAGE);
			synchronized (inputLock) {
				cerrado = true;
				inputLock.notifyAll();
			}
			if (frame != null) {
				frame.dispose();
			}
			System.exit(0);
		});
	}

	@Override
	public void salidaDeSala() {
		SwingUtilities.invokeLater(() -> {
			synchronized (inputLock) {
				colaAcciones.clear();
			}
			timerFase.stop();
			lblTemporizador.setVisible(false);
			enJuego = false;
			soyAnfitrion = false;
			miNick = "";
			faseActual = "";
			miRol = "";
			estoyVivo = true;
			yaVotoDia = false;
			yaActuoNoche = false;
			brujaUsoMatar = false;
			brujaUsoSalvar = false;
			jugadoresSala.clear();
			jugadoresVivos.clear();
			companerosLobo.clear();
			rolesConocidos.clear();
			txtLog.setText("");
			txtChat.setText("");
			lblTituloSala.setText("Sala");
			lblConfigResumen.setText("<html><span style='color:#94A3B8'>Reglas cargando...</span></html>");
			lblBadgeAnfitrion.setVisible(false);
			lblErrorNick.setText(" ");
			lblErrorSalas.setText(" ");
			refrescarListaJugadores();
			actualizarBadgeFase();
			actualizarBadgeRol();
			actualizarControlesJuego();
		});
	}

	@Override
	public void cerrarInterfaz() {
		SwingUtilities.invokeLater(() -> {
			timerFase.stop();
			frame.dispose();
			System.exit(0);
		});
	}

	// =========================================================================
	// Auxiliares de sincronizacion y estado
	// =========================================================================

	private String esperarTexto() {
		synchronized (inputLock) {
			if (cerrado) {
				return null;
			}
			respuestaTexto = null;
			esperandoTexto = true;
			while (esperandoTexto && !cerrado) {
				try {
					inputLock.wait();
				} catch (InterruptedException e) {
					return null;
				}
			}
			return cerrado ? null : respuestaTexto;
		}
	}

	private void entregarTexto(String valor) {
		synchronized (inputLock) {
			respuestaTexto = valor;
			esperandoTexto = false;
			inputLock.notifyAll();
		}
	}

	private void entregarCrearSala(Boolean crear) {
		synchronized (inputLock) {
			respuestaCrearSala = crear;
			esperandoCrearSala = false;
			inputLock.notifyAll();
		}
	}

	private void entregarConfigForm(ConfigFormSnapshot snap) {
		synchronized (inputLock) {
			configPendiente = snap;
			volverDesdeConfig = false;
			inputLock.notifyAll();
		}
	}

	private void entregarConfigVolver() {
		synchronized (inputLock) {
			configPendiente = null;
			volverDesdeConfig = true;
			inputLock.notifyAll();
		}
	}

	private void encolarAccion(Accion a) {
		String arg = a.getArgumento();
		boolean objetivoValido = arg != null && jugadoresVivos.stream().anyMatch(v -> v.equalsIgnoreCase(arg));
		if (a.getTipo() == Accion.Tipo.PASAR && Protocolo.FASE_VOTACION.equals(faseActual) && estoyVivo) {
			yaVotoDia = true;
		} else if (a.getTipo() == Accion.Tipo.VOTAR && Protocolo.FASE_VOTACION.equals(faseActual)
				&& estoyVivo && objetivoValido && !arg.equalsIgnoreCase(miNick)) {
			yaVotoDia = true;
		} else if (a.getTipo() == Accion.Tipo.MATAR && Protocolo.FASE_NOCHE.equals(faseActual)
				&& estoyVivo && objetivoValido && !arg.equalsIgnoreCase(miNick)
				&& companerosLobo.stream().noneMatch(c -> c.equalsIgnoreCase(arg))) {
			yaActuoNoche = true;
			if (Protocolo.ROL_BRUJA.equals(miRol)) {
				brujaUsoMatar = true;
			}
		} else if (a.getTipo() == Accion.Tipo.SALVAR && Protocolo.FASE_NOCHE.equals(faseActual)
				&& estoyVivo && objetivoValido && Protocolo.ROL_BRUJA.equals(miRol)) {
			yaActuoNoche = true;
			brujaUsoSalvar = true;
		} else if (a.getTipo() == Accion.Tipo.VER && Protocolo.FASE_NOCHE.equals(faseActual)
				&& estoyVivo && objetivoValido && !arg.equalsIgnoreCase(miNick) && Protocolo.ROL_VIDENTE.equals(miRol)) {
			yaActuoNoche = true;
		}
		actualizarControlesJuego();

		synchronized (inputLock) {
			colaAcciones.offer(a);
			inputLock.notifyAll();
		}
	}

	private void cerrarPorUsuario() {
		synchronized (inputLock) {
			cerrado = true;
			esperandoTexto = false;
			esperandoCrearSala = false;
			if (enJuego) {
				colaAcciones.offer(new Accion(Accion.Tipo.SALIR));
			}
			inputLock.notifyAll();
		}
		if (timerFase != null) {
			timerFase.stop();
		}
		frame.dispose();
	}

	// =========================================================================
	// Actualizacion visual del panel de juego
	// =========================================================================

	private void refrescarListaJugadores() {
		String seleccionado = listaJugadores.getSelectedValue();
		modeloListaJugadores.clear();
		for (String j : jugadoresSala) {
			modeloListaJugadores.addElement(j);
		}
		if (seleccionado != null && jugadoresSala.contains(seleccionado)) {
			listaJugadores.setSelectedValue(seleccionado, true);
		}
	}

	private void actualizarBadgeFase() {
		if (faseActual.isEmpty()) {
			lblBadgeFase.setText("LOBBY");
			lblBadgeFase.setBackground(new Color(71, 85, 105));
		} else {
			lblBadgeFase.setText(faseActual);
			lblBadgeFase.setBackground(colorPorFase(faseActual));
		}
	}

	private void actualizarBadgeRol() {
		if (miRol.isEmpty()) {
			lblBadgeRol.setText("Sin rol");
			lblBadgeRol.setBackground(BG_ELEVATED);
		} else if (!estoyVivo) {
			lblBadgeRol.setText(miRol + " (MUERTO)");
			lblBadgeRol.setBackground(new Color(88, 28, 135));
		} else {
			lblBadgeRol.setText(miRol);
			lblBadgeRol.setBackground(colorPorRol(miRol));
		}
	}

	private void iniciarTemporizador(int segundos) {
		segundosRestantes = Math.max(0, segundos);
		if (segundosRestantes <= 0) {
			timerFase.stop();
			lblTemporizador.setVisible(false);
			return;
		}
		lblTemporizador.setText(segundosRestantes + "s");
		lblTemporizador.setBackground(BG_ELEVATED);
		lblTemporizador.setVisible(true);
		timerFase.restart();
	}

	private void actualizarTickTemporizador() {
		if (segundosRestantes <= 1) {
			segundosRestantes = 0;
			timerFase.stop();
			lblTemporizador.setText("0s");
			return;
		}
		segundosRestantes--;
		lblTemporizador.setText(segundosRestantes + "s");
		lblTemporizador.setBackground(segundosRestantes <= 5 ? ACCENT_RED : BG_ELEVATED);
	}

	private void actualizarControlesJuego() {
		boolean enLobby = faseActual.isEmpty();
		btnEditarSala.setVisible(enLobby && soyAnfitrion);
		btnEmpezar.setVisible(enLobby && soyAnfitrion);

		String objetivo = listaJugadores.getSelectedValue();
		boolean hayObjetivoVivo = objetivo != null && jugadoresVivos.contains(objetivo);
		boolean esOtroVivo = hayObjetivoVivo && !objetivo.equals(miNick);
		boolean noche = Protocolo.FASE_NOCHE.equals(faseActual);
		boolean votacion = Protocolo.FASE_VOTACION.equals(faseActual);

		boolean esLobo = Protocolo.ROL_LOBO.equals(miRol);
		boolean esBruja = Protocolo.ROL_BRUJA.equals(miRol);
		boolean esVidente = Protocolo.ROL_VIDENTE.equals(miRol);

		btnMatar.setVisible(!enLobby && (esLobo || esBruja));
		btnSalvar.setVisible(!enLobby && esBruja);
		btnVer.setVisible(!enLobby && esVidente);
		btnVotar.setVisible(!enLobby);
		btnPasar.setVisible(!enLobby);

		btnMatar.setEnabled(noche && estoyVivo && !yaActuoNoche && esOtroVivo
				&& !(esLobo && companerosLobo.contains(objetivo))
				&& !(esBruja && brujaUsoMatar));
		btnSalvar.setEnabled(noche && estoyVivo && !yaActuoNoche && hayObjetivoVivo
				&& esBruja && !brujaUsoSalvar);
		btnVer.setEnabled(noche && estoyVivo && !yaActuoNoche && esOtroVivo && esVidente);
		btnVotar.setEnabled(votacion && estoyVivo && !yaVotoDia && esOtroVivo);
		btnPasar.setEnabled(votacion && estoyVivo && !yaVotoDia);

		boolean puedeChatear = !estoyVivo || !noche || esLobo;
		txtChat.setEnabled(puedeChatear);
		btnEnviarChat.setEnabled(puedeChatear);
		if (!estoyVivo) {
			lblEstadoChat.setText("Canal: Muertos");
			lblEstadoChat.setForeground(ACCENT_VIOLET);
		} else if (noche && esLobo) {
			lblEstadoChat.setText("Canal: Lobos");
			lblEstadoChat.setForeground(ACCENT_RED);
		} else if (noche) {
			lblEstadoChat.setText("Chat silenciado de noche");
			lblEstadoChat.setForeground(TEXT_MUTED);
		} else {
			lblEstadoChat.setText(enLobby ? "Canal: Sala" : "Canal: Todos");
			lblEstadoChat.setForeground(ACCENT_EMERALD);
		}

		if (enLobby) {
			lblPistaAccion.setText(soyAnfitrion ? "Pulsa Empezar cuando esteis listos." : "Esperando al anfitrion...");
		} else if (!estoyVivo) {
			lblPistaAccion.setText("Has muerto. Puedes hablar en el chat de muertos.");
		} else if (noche) {
			if (yaActuoNoche) {
				lblPistaAccion.setText("Accion nocturna enviada.");
			} else if (esLobo || esBruja || esVidente) {
				lblPistaAccion.setText("Selecciona un jugador de la lista y actua.");
			} else {
				lblPistaAccion.setText("El pueblo duerme...");
			}
		} else if (votacion) {
			lblPistaAccion.setText(yaVotoDia ? "Voto registrado. Esperando al resto..." : "Elige a quien votar o pasa el voto.");
		} else {
			lblPistaAccion.setText("Debatid para descubrir a los lobos.");
		}
	}

	private void agregarLog(String prefijo, Color colorPrefijo, boolean negrita, String resto, Color colorResto) {
		try {
			if (!prefijo.isEmpty()) {
				SimpleAttributeSet attrP = new SimpleAttributeSet();
				StyleConstants.setForeground(attrP, colorPrefijo);
				StyleConstants.setBold(attrP, negrita);
				docLog.insertString(docLog.getLength(), prefijo, attrP);
			}
			if (!resto.isEmpty()) {
				SimpleAttributeSet attrR = new SimpleAttributeSet();
				StyleConstants.setForeground(attrR, colorResto);
				docLog.insertString(docLog.getLength(), resto, attrR);
			}
			docLog.insertString(docLog.getLength(), "\n", null);
			txtLog.setCaretPosition(docLog.getLength());
		} catch (BadLocationException ignored) {
		}
	}

	private ConfigFormSnapshot mostrarDialogoEditarSala() {
		JDialog dialog = new JDialog(frame, "Editar configuracion de la sala", true);
		dialog.setSize(520, 520);
		dialog.setLocationRelativeTo(frame);
		dialog.getContentPane().setBackground(BG_CARD);
		dialog.setLayout(new BorderLayout(0, 14));
		((JComponent) dialog.getContentPane()).setBorder(new EmptyBorder(20, 22, 20, 22));

		JLabel titulo = crearTitulo("Editar sala", 20);
		dialog.add(titulo, BorderLayout.NORTH);

		ConfigFormPanel form = new ConfigFormPanel(ultimaConfig);
		dialog.add(form, BorderLayout.CENTER);

		final ConfigFormSnapshot[] res = new ConfigFormSnapshot[1];
		JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
		botones.setOpaque(false);

		ModernButton btnCancelar = new ModernButton("Cancelar", new Color(51, 65, 85), new Color(71, 85, 105));
		btnCancelar.setPreferredSize(new Dimension(110, 38));
		btnCancelar.addActionListener(e -> dialog.dispose());

		ModernButton btnGuardar = new ModernButton("Guardar cambios", ACCENT_INDIGO, ACCENT_INDIGO_HOVER);
		btnGuardar.setPreferredSize(new Dimension(150, 38));
		btnGuardar.addActionListener(e -> {
			ConfigFormSnapshot snap = form.construirSnapshot();
			if (snap != null) {
				res[0] = snap;
				dialog.dispose();
			}
		});

		botones.add(btnCancelar);
		botones.add(btnGuardar);
		dialog.add(botones, BorderLayout.SOUTH);
		dialog.setVisible(true);
		return res[0];
	}

	// =========================================================================
	// Helpers de diseño y componentes personalizados
	// =========================================================================

	private static Color colorPorFase(String fase) {
		switch (fase) {
		case Protocolo.FASE_NOCHE:    return new Color(67, 56, 202);
		case Protocolo.FASE_DEBATE:   return new Color(180, 83, 9);
		case Protocolo.FASE_VOTACION: return new Color(185, 28, 28);
		default:                      return new Color(71, 85, 105);
		}
	}

	private static Color colorPorRol(String rol) {
		switch (rol) {
		case Protocolo.ROL_LOBO:    return ACCENT_RED;
		case Protocolo.ROL_BRUJA:   return ACCENT_VIOLET;
		case Protocolo.ROL_VIDENTE: return ACCENT_CYAN;
		case Protocolo.ROL_ALDEANO: return ACCENT_EMERALD;
		default:                    return BG_ELEVATED;
		}
	}

	private JPanel crearFondoCentrado() {
		JPanel panel = new JPanel(new GridBagLayout());
		panel.setBackground(BG_APP);
		return panel;
	}

	private RoundedPanel crearTarjetaAuth(int width) {
		RoundedPanel card = new RoundedPanel(20, BG_CARD, BORDER_SUBTLE);
		card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
		card.setBorder(new EmptyBorder(30, 32, 30, 32));
		card.setPreferredSize(new Dimension(width, 380));
		return card;
	}

	private JLabel crearTitulo(String texto, int size) {
		JLabel lbl = new JLabel(texto);
		lbl.setFont(fuente(Font.BOLD, size));
		lbl.setForeground(TEXT_PRIMARY);
		return lbl;
	}

	private JLabel crearSubtitulo(String texto) {
		JLabel lbl = new JLabel(texto);
		lbl.setFont(fuente(Font.PLAIN, 13));
		lbl.setForeground(TEXT_MUTED);
		return lbl;
	}

	private JLabel crearEtiquetaCampo(String texto) {
		JLabel lbl = new JLabel(texto);
		lbl.setFont(fuente(Font.BOLD, 12));
		lbl.setForeground(TEXT_MUTED);
		lbl.setAlignmentX(Component.CENTER_ALIGNMENT);
		return lbl;
	}

	private JLabel crearLabelError() {
		JLabel lbl = new JLabel(" ");
		lbl.setFont(fuente(Font.PLAIN, 12));
		lbl.setForeground(new Color(252, 165, 165));
		lbl.setAlignmentX(Component.CENTER_ALIGNMENT);
		return lbl;
	}

	private JTextField crearCampoTexto(String valorInicial) {
		JTextField tf = new JTextField(valorInicial);
		tf.setBackground(BG_INPUT);
		tf.setForeground(TEXT_PRIMARY);
		tf.setCaretColor(TEXT_PRIMARY);
		tf.setFont(fuente(Font.PLAIN, 14));
		Border outer = BorderFactory.createLineBorder(BORDER_SUBTLE, 1, true);
		Border inner = new EmptyBorder(8, 12, 8, 12);
		tf.setBorder(BorderFactory.createCompoundBorder(outer, inner));
		return tf;
	}

	private JLabel crearBadge(String texto, Color bg) {
		JLabel lbl = new JLabel(texto) {
			@Override
			protected void paintComponent(Graphics g) {
				Graphics2D g2 = (Graphics2D) g.create();
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setColor(getBackground());
				g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
				g2.dispose();
				super.paintComponent(g);
			}
		};
		lbl.setOpaque(false);
		lbl.setBackground(bg);
		lbl.setForeground(TEXT_PRIMARY);
		lbl.setFont(fuente(Font.BOLD, 12));
		lbl.setBorder(new EmptyBorder(4, 10, 4, 10));
		return lbl;
	}

	private static JSpinner crearSpinner(int val, int min, int max) {
		JSpinner sp = new JSpinner(new SpinnerNumberModel(val, min, max, 1));
		sp.setFont(fuente(Font.PLAIN, 13));
		JComponent editor = sp.getEditor();
		if (editor instanceof JSpinner.DefaultEditor) {
			JTextField tf = ((JSpinner.DefaultEditor) editor).getTextField();
			tf.setBackground(BG_INPUT);
			tf.setForeground(TEXT_PRIMARY);
			tf.setCaretColor(TEXT_PRIMARY);
			tf.setHorizontalAlignment(SwingConstants.CENTER);
		}
		sp.setBorder(BorderFactory.createLineBorder(BORDER_SUBTLE));
		return sp;
	}

	// =========================================================================
	// Clases internas auxiliares
	// =========================================================================

	private static class ConfigFormSnapshot {
		final String nombre;
		final int max;
		final int lobos;
		final int brujas;
		final int videntes;
		final List<String> avanzadas;

		ConfigFormSnapshot(String nombre, int max, int lobos, int brujas, int videntes, List<String> avanzadas) {
			this.nombre = nombre;
			this.max = max;
			this.lobos = lobos;
			this.brujas = brujas;
			this.videntes = videntes;
			this.avanzadas = avanzadas;
		}
	}

	private class ConfigFormPanel extends JPanel {
		private static final long serialVersionUID = 1L;
		private final JTextField txtNombre;
		private final JSpinner spMax;
		private final JSpinner spLobos;
		private final JSpinner spBrujas;
		private final JSpinner spVidentes;
		private final JCheckBox chkRevelar;
		private final JCheckBox chkVotoPublico;
		private final JSpinner spNoche;
		private final JSpinner spDebate;
		private final JSpinner spVotacion;
		private final JLabel lblResumen;
		private final JLabel lblError;

		ConfigFormPanel(List<String> inicial) {
			setOpaque(false);
			setLayout(new GridBagLayout());
			GridBagConstraints gbc = new GridBagConstraints();
			gbc.fill = GridBagConstraints.HORIZONTAL;
			gbc.insets = new Insets(5, 6, 5, 6);

			txtNombre = crearCampoTexto("Sala de Lobos");
			spMax = crearSpinner(6, Protocolo.MIN_JUGADORES, Protocolo.MAX_JUGADORES);
			spLobos = crearSpinner(1, 1, 2);
			spBrujas = crearSpinner(1, 0, 5);
			spVidentes = crearSpinner(1, 0, 4);

			chkRevelar = crearCheck("Revelar rol al morir", true);
			chkVotoPublico = crearCheck("Votacion publica", false);
			spNoche = crearSpinner(30, 5, 300);
			spDebate = crearSpinner(60, 5, 300);
			spVotacion = crearSpinner(20, 5, 300);

			lblResumen = new JLabel();
			lblResumen.setFont(fuente(Font.PLAIN, 12));
			lblResumen.setForeground(ACCENT_CYAN);

			lblError = crearLabelError();

			int row = 0;
			agregarFila(gbc, row++, "Nombre de la sala", txtNombre);
			agregarFila(gbc, row++, "Maximo de jugadores (" + Protocolo.MIN_JUGADORES + "-" + Protocolo.MAX_JUGADORES + ")", spMax);
			agregarFila(gbc, row++, "Lobos", spLobos);
			agregarFila(gbc, row++, "Brujas", spBrujas);
			agregarFila(gbc, row++, "Videntes", spVidentes);

			gbc.gridx = 0;
			gbc.gridy = row;
			add(chkRevelar, gbc);
			gbc.gridx = 1;
			add(chkVotoPublico, gbc);
			row++;

			agregarFila(gbc, row++, "Noche (seg)", spNoche);
			agregarFila(gbc, row++, "Debate (seg)", spDebate);
			agregarFila(gbc, row++, "Votacion (seg)", spVotacion);

			gbc.gridx = 0;
			gbc.gridy = row++;
			gbc.gridwidth = 2;
			add(lblResumen, gbc);

			gbc.gridy = row;
			add(lblError, gbc);

			spMax.addChangeListener(e -> ajustarLimites());
			spLobos.addChangeListener(e -> ajustarLimites());
			spBrujas.addChangeListener(e -> ajustarLimites());
			spVidentes.addChangeListener(e -> ajustarLimites());

			cargarDesdeConfig(inicial);
		}

		private JCheckBox crearCheck(String texto, boolean sel) {
			JCheckBox chk = new JCheckBox(texto, sel);
			chk.setOpaque(false);
			chk.setForeground(TEXT_PRIMARY);
			chk.setFont(fuente(Font.PLAIN, 13));
			return chk;
		}

		private void agregarFila(GridBagConstraints gbc, int row, String label, Component comp) {
			gbc.gridwidth = 1;
			gbc.gridy = row;
			gbc.gridx = 0;
			gbc.weightx = 0.55;
			JLabel lbl = new JLabel(label);
			lbl.setFont(fuente(Font.PLAIN, 13));
			lbl.setForeground(TEXT_MUTED);
			add(lbl, gbc);

			gbc.gridx = 1;
			gbc.weightx = 0.45;
			add(comp, gbc);
		}

		void cargarDesdeConfig(List<String> cfg) {
			if (cfg != null && cfg.size() >= 10) {
				txtNombre.setText(cfg.get(0));
				spMax.setValue(clamp(parseIntOr(cfg.get(1), 6), Protocolo.MIN_JUGADORES, Protocolo.MAX_JUGADORES));
				ajustarLimites();
				spLobos.setValue(clamp(parseIntOr(cfg.get(2), 1), 1, ((Number) ((SpinnerNumberModel) spLobos.getModel()).getMaximum()).intValue()));
				ajustarLimites();
				spBrujas.setValue(clamp(parseIntOr(cfg.get(3), 1), 0, ((Number) ((SpinnerNumberModel) spBrujas.getModel()).getMaximum()).intValue()));
				ajustarLimites();
				spVidentes.setValue(clamp(parseIntOr(cfg.get(4), 1), 0, ((Number) ((SpinnerNumberModel) spVidentes.getModel()).getMaximum()).intValue()));
				chkRevelar.setSelected("1".equals(cfg.get(5)));
				chkVotoPublico.setSelected("1".equals(cfg.get(6)));
				spNoche.setValue(clamp(parseIntOr(cfg.get(7), 30), 5, 300));
				spDebate.setValue(clamp(parseIntOr(cfg.get(8), 60), 5, 300));
				spVotacion.setValue(clamp(parseIntOr(cfg.get(9), 20), 5, 300));
			}
			ajustarLimites();
		}

		private void ajustarLimites() {
			int max = (Integer) spMax.getValue();
			int maxLobos = Math.max(1, (max - 1) / 2);
			int lob = clamp((Integer) spLobos.getValue(), 1, maxLobos);
			((SpinnerNumberModel) spLobos.getModel()).setMaximum(maxLobos);
			if (!Integer.valueOf(lob).equals(spLobos.getValue())) {
				spLobos.setValue(lob);
			}

			int maxBrujas = Math.max(0, max - lob);
			int bru = clamp((Integer) spBrujas.getValue(), 0, maxBrujas);
			((SpinnerNumberModel) spBrujas.getModel()).setMaximum(maxBrujas);
			if (!Integer.valueOf(bru).equals(spBrujas.getValue())) {
				spBrujas.setValue(bru);
			}

			int maxVidentes = Math.max(0, max - lob - bru);
			int vid = clamp((Integer) spVidentes.getValue(), 0, maxVidentes);
			((SpinnerNumberModel) spVidentes.getModel()).setMaximum(maxVidentes);
			if (!Integer.valueOf(vid).equals(spVidentes.getValue())) {
				spVidentes.setValue(vid);
			}

			int aldeanos = max - lob - bru - vid;
			int minimoEmpezar = Math.max(Protocolo.MIN_JUGADORES, Math.max(lob + bru + vid, 2 * lob + 1));
			lblResumen.setText("Aldeanos (con sala llena): " + aldeanos + "  |  Minimo para empezar: " + minimoEmpezar);
		}

		ConfigFormSnapshot construirSnapshot() {
			String nombre = Protocolo.limpiarTexto(txtNombre.getText());
			if (nombre.isEmpty()) {
				lblError.setText("El nombre de la sala no puede estar vacio.");
				return null;
			}
			lblError.setText(" ");
			List<String> avanzadas = List.of(
					chkRevelar.isSelected() ? "1" : "0",
					chkVotoPublico.isSelected() ? "1" : "0",
					String.valueOf(spNoche.getValue()),
					String.valueOf(spDebate.getValue()),
					String.valueOf(spVotacion.getValue())
			);
			return new ConfigFormSnapshot(nombre, (Integer) spMax.getValue(),
					(Integer) spLobos.getValue(), (Integer) spBrujas.getValue(),
					(Integer) spVidentes.getValue(), avanzadas);
		}

		private int parseIntOr(String s, int def) {
			try {
				return Integer.parseInt(s.trim());
			} catch (NumberFormatException e) {
				return def;
			}
		}

		private int clamp(int v, int min, int max) {
			return Math.max(min, Math.min(max, v));
		}
	}

	private static class SalasTableModel extends AbstractTableModel {
		private static final long serialVersionUID = 1L;
		private static final String[] COLS = { "ID", "Nombre de sala", "Jugadores", "Estado" };
		private final transient List<String[]> filas = new ArrayList<>();

		void actualizar(List<String> salasFormateadas) {
			filas.clear();
			for (String s : salasFormateadas) {
				// Formato recibido desde Listener: "[ID 1] Nombre (2/6) - ESPERANDO"
				String id = "";
				String nombre = s;
				String jugadores = "";
				String estado = "";
				if (s.startsWith("[ID ") && s.contains("] ")) {
					int finId = s.indexOf("] ");
					id = s.substring(4, finId).trim();
					String resto = s.substring(finId + 2);
					int sepEstado = resto.lastIndexOf(" - ");
					if (sepEstado >= 0) {
						estado = resto.substring(sepEstado + 3).trim();
						resto = resto.substring(0, sepEstado);
					}
					int parIni = resto.lastIndexOf(" (");
					if (parIni >= 0 && resto.endsWith(")")) {
						jugadores = resto.substring(parIni + 2, resto.length() - 1);
						nombre = resto.substring(0, parIni);
					} else {
						nombre = resto;
					}
				}
				filas.add(new String[] { id, nombre, jugadores, estado });
			}
			fireTableDataChanged();
		}

		String getIdAt(int row) {
			return filas.get(row)[0];
		}

		@Override public int getRowCount() { return filas.size(); }
		@Override public int getColumnCount() { return COLS.length; }
		@Override public String getColumnName(int col) { return COLS[col]; }
		@Override public Object getValueAt(int row, int col) { return filas.get(row)[col]; }
	}

	private class JugadorCellRenderer extends JPanel implements ListCellRenderer<String> {
		private static final long serialVersionUID = 1L;
		private final JLabel lblInicial = new JLabel("", SwingConstants.CENTER);
		private final JLabel lblNombre = new JLabel();
		private final JLabel lblTag = new JLabel();

		JugadorCellRenderer() {
			setLayout(new BorderLayout(10, 0));
			setBorder(new EmptyBorder(5, 10, 5, 10));
			lblInicial.setPreferredSize(new Dimension(26, 26));
			lblInicial.setFont(fuente(Font.BOLD, 12));
			lblInicial.setForeground(TEXT_PRIMARY);
			lblInicial.setOpaque(true);
			lblNombre.setFont(fuente(Font.BOLD, 13));
			lblTag.setFont(fuente(Font.PLAIN, 11));
			add(lblInicial, BorderLayout.WEST);
			add(lblNombre, BorderLayout.CENTER);
			add(lblTag, BorderLayout.EAST);
		}

		@Override
		public Component getListCellRendererComponent(JList<? extends String> list, String nick, int index,
				boolean isSelected, boolean cellHasFocus) {
			boolean vivo = jugadoresVivos.contains(nick);
			boolean esTu = nick.equals(miNick);
			String rolConocido = rolesConocidos.get(nick);

			setBackground(isSelected ? new Color(55, 48, 163) : BG_ELEVATED);
			lblInicial.setText(nick.isEmpty() ? "?" : nick.substring(0, 1).toUpperCase());
			lblInicial.setBackground(vivo ? ACCENT_INDIGO : new Color(71, 85, 105));

			lblNombre.setText(nick + (esTu ? " (tu)" : ""));
			lblNombre.setForeground(vivo ? TEXT_PRIMARY : TEXT_MUTED);

			if (!vivo) {
				lblTag.setText(rolConocido != null ? "MUERTO (" + rolConocido + ")" : "MUERTO");
				lblTag.setForeground(ACCENT_RED);
			} else if (rolConocido != null && !esTu) {
				lblTag.setText(rolConocido);
				lblTag.setForeground(colorPorRol(rolConocido));
			} else {
				lblTag.setText(faseActual.isEmpty() ? "" : "VIVO");
				lblTag.setForeground(ACCENT_EMERALD);
			}
			return this;
		}
	}

	private static class RoundedPanel extends JPanel {
		private static final long serialVersionUID = 1L;
		private final int radius;
		private final Color bg;
		private final Color borderColor;

		RoundedPanel(int radius, Color bg, Color borderColor) {
			this.radius = radius;
			this.bg = bg;
			this.borderColor = borderColor;
			setOpaque(false);
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(bg);
			g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
			g2.setColor(borderColor);
			g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
			g2.dispose();
			super.paintComponent(g);
		}
	}

	private static class ModernButton extends JButton {
		private static final long serialVersionUID = 1L;
		private final Color normal;
		private final Color hover;
		private boolean hovering = false;

		ModernButton(String text, Color normal, Color hover) {
			super(text);
			this.normal = normal;
			this.hover = hover;
			setContentAreaFilled(false);
			setFocusPainted(false);
			setBorderPainted(false);
			setForeground(TEXT_PRIMARY);
			setFont(fuente(Font.BOLD, 13));
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			addMouseListener(new MouseAdapter() {
				@Override public void mouseEntered(MouseEvent e) { hovering = true; repaint(); }
				@Override public void mouseExited(MouseEvent e) { hovering = false; repaint(); }
			});
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			Color c;
			if (!isEnabled()) {
				c = new Color(51, 65, 85, 140);
			} else if (getModel().isPressed()) {
				c = hover.darker();
			} else if (hovering) {
				c = hover;
			} else {
				c = normal;
			}
			g2.setColor(c);
			g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
			g2.dispose();
			super.paintComponent(g);
		}
	}

	/** Emblema vectorial de luna y silueta nocturna para la pantalla de bienvenida. */
	private static class MoonEmblem extends JComponent {
		private static final long serialVersionUID = 1L;
		MoonEmblem() {
			setPreferredSize(new Dimension(72, 72));
			setMaximumSize(new Dimension(72, 72));
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setPaint(new GradientPaint(0, 0, ACCENT_INDIGO, getWidth(), getHeight(), ACCENT_VIOLET));
			g2.fillOval(4, 4, 64, 64);

			g2.setColor(new Color(254, 240, 138));
			g2.fillOval(18, 16, 36, 36);
			g2.setColor(ACCENT_INDIGO);
			g2.fillOval(28, 14, 32, 32);

			g2.setColor(TEXT_PRIMARY);
			int cx = 48;
			int cy = 26;
			int[] xs = { cx, cx + 2, cx + 7, cx + 2, cx, cx - 2, cx - 7, cx - 2 };
			int[] ys = { cy - 7, cy - 2, cy, cy + 2, cy + 7, cy + 2, cy, cy - 2 };
			g2.fillPolygon(xs, ys, xs.length);
			g2.dispose();
		}
	}
}