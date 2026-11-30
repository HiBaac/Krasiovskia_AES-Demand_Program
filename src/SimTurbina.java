import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.*;

// ===================== SIMULADOR DO TURBOGERADOR (TG-5) =====================
// Segue os painéis da Unit 3 do jogo (painel vertical cinzento por cima, consola azul por baixo);
// os comandos clicam-se na própria consola. Painéis:
//  Turbina  — Isolation Valve 1 / 2, Steam Inlet Valve, conta-rotações (×100 rpm), Inlet Pressure,
//             Acceleration (α), luzes Steam Isolation / Sufficient Pressure / Low RPM / Correct Speed
//  Gerador  — excitação (tensão do gerador), TG-5 Frequency, sincronoscópio, Select TG-5,
//             Select Synchroscope, Synchronize TG-5, potência em MW
// Trips: aceleração acima de 250 α, sobrevelocidade, sincronizar fora de fase / com tensão errada,
//        perda de excitação com a turbina na rede e o disparo de emergência.
//
// Física simples (de 0,1 em 0,1 s), acertada com o vídeo do jogo:
//   - os separadores (БС) devem estar a ~7 MPa; ao carregar a turbina a pressão cai um pouco (é normal)
//   - cada Isolation Valve aberta deixa passar metade do vapor: com 1 válvula as 3000 rpm ficam
//     à volta de 30 % de Steam Inlet; com as 2 é metade, ~15 %
//   vapor = 20,3 · válvula · (p/650) · (nº de isolamentos abertos / 2)
//   α (rpm/s) = vapor − 0,1·rpm − 5        (acima de 250 α dispara)
//   na rede: a rede segura as 3000 rpm e o vapor a mais vira potência
//   excitação: Exciter Relay fechado + Adjust Excitation; a rede está a ~20 kV
public class SimTurbina {

    // ---- números do modelo ----
    static final double RPM_NOMINAL = 3000, REDE_HZ = 50, REDE_KV = 20;
    static final double P_NOMINAL = 650;           // kPa com as duas válvulas de isolamento abertas
    static final double P_SUFICIENTE = 400;
    static final double ALFA_MAX = 250;            // acima disto: trip por aceleração excessiva
    static final double RPM_MAX = 3300;            // sobrevelocidade (110 %)
    static final double K_VAPOR = 305.0 / 15, K_ATRITO = 0.1, ATRITO_FIXO = 5, K_MW = 0.29;
    static final double MPA_SEPARADORES = 7.0;     // pressão normal dos separadores (БС)
    static final double DF_SYNC = 0.25, FASE_SYNC = 20, DV_SYNC = 1.0;

    // ---- estado ----
    boolean isol1, isol2;                  // válvulas de isolamento de vapor
    double pressao;                        // kPa do vapor antes da Steam Inlet (o que acende "Sufficient Pressure")
    double pressaoEntrada;                 // Inlet Pressure: kPa do vapor que bate nas pás (depois da Steam Inlet)
    double valvula;                        // Steam Inlet Valve, 0..100 %
    double rpm, alfa;                      // rotação e aceleração (rpm/s)
    double excitacao;                      // 0..100 %
    boolean releExcitacao;                 // Exciter Relay fechado: sem ele a excitação não chega ao gerador
    boolean selTg, selScope, sincronizada;
    double fase;                           // ângulo do sincronoscópio, -180..180 (0 = em cima)
    double mw;                             // potência para a rede
    boolean disparada;
    boolean rundown;                       // Desync & Rundown: o vapor vai fechando devagar e a turbina abranda
    boolean travagem;                      // Emergency Unloading: a turbina para logo
    String motivo;                         // chave do texto do trip / aviso
    private String aviso;
    private boolean avisoGrave;
    private long avisoDesde;
    private double semExcitacao;           // segundos seguidos na rede com pouca excitação

    private Map<String, String> tx;
    private final Runnable redesenhar;

    SimTurbina(Runnable redesenhar) {
        this.redesenhar = redesenhar;
        new Timer(100, e -> passo(0.1)).start();
    }

    void repor() {
        isol1 = isol2 = false;
        pressao = pressaoEntrada = valvula = rpm = alfa = excitacao = mw = 0;
        selTg = selScope = sincronizada = disparada = releExcitacao = rundown = travagem = false;
        fase = 0;
        motivo = null;
        aviso = null;
        semExcitacao = 0;
    }

    // ===================== FÍSICA =====================
    double frequencia() { return rpm / RPM_NOMINAL * REDE_HZ; }

    // tensão do gerador: cresce com a excitação e com a rotação; na rede fica presa à tensão da rede
    double tensao() {
        double v = releExcitacao ? 25.0 * excitacao / 100.0 * Math.min(1.1, rpm / RPM_NOMINAL) : 0;
        return sincronizada ? REDE_KV + (v - REDE_KV) * 0.15 : v;
    }

    private int isolamentosAbertos() { return (isol1 ? 1 : 0) + (isol2 ? 1 : 0); }

    // fração do vapor máximo que está a passar para a turbina (0..1)
    double caudal() { return valvula / 100.0 * isolamentosAbertos() / 2.0 * (pressao / P_NOMINAL); }

    private double vapor() { return K_VAPOR * 100 * caudal(); }

    // pressão dos separadores (MPa): ~7, cai um pouco quando a turbina gasta vapor
    double pressaoSeparadores() { return MPA_SEPARADORES - 0.7 * caudal(); }

    // corrente do enrolamento de campo (kA) e tensão de excitação (V), como os indicadores do jogo
    double correnteCampo() { return releExcitacao ? excitacao / 100.0 * 4.2 : 0; }
    double tensaoExcitacao() { return releExcitacao ? excitacao / 100.0 * 520 : 0; }

    void passo(double dt) {
        double alvoP = isolamentosAbertos() > 0 ? P_NOMINAL : 0;     // com uma válvula já há pressão (menos caudal)
        pressao += (alvoP - pressao) * Math.min(1, dt / 3.0);
        // nas pás a pressão depende do vapor que passa: válvula fechada = 0; vazio (~15 %) ≈ 100 kPa
        pressaoEntrada += (P_NOMINAL * caudal() - pressaoEntrada) * Math.min(1, dt / 1.0);
        if (disparada) valvula = 0;
        // Desync & Rundown: a Steam Inlet fecha aos poucos (1,5 %/s) e a turbina vai parando devagar
        if (rundown) {
            valvula = Math.max(0, valvula - 1.5 * dt);
            if (valvula == 0 && rpm == 0) rundown = false;
        }

        if (sincronizada) {
            rpm = RPM_NOMINAL;                                  // a rede segura a rotação
            alfa = 0;
            mw = K_MW * (vapor() - K_ATRITO * RPM_NOMINAL - ATRITO_FIXO);
            fase = 0;
            // perda de excitação na rede: o gerador deixa de segurar o campo → trip
            semExcitacao = excitacao < 30 || !releExcitacao ? semExcitacao + dt : 0;
            if (semExcitacao > 1.5) disparar("simTrLoF");
        } else {
            semExcitacao = 0;
            mw = 0;
            alfa = vapor() - K_ATRITO * rpm - (rpm > 0 || vapor() > 0 ? ATRITO_FIXO : 0);
            if (travagem && rpm > 0) alfa = -1500;              // descarga de emergência: para em ~2 s
            rpm = Math.max(0, rpm + alfa * dt);
            if (rpm == 0 && alfa < 0) alfa = 0;
            if (selTg && selScope && rpm > 0) {
                fase += 360 * (frequencia() - REDE_HZ) * dt;
                fase = ((fase + 180) % 360 + 360) % 360 - 180;
            }
            if (!disparada && alfa > ALFA_MAX) disparar("simTrAcc");
            if (!disparada && rpm > RPM_MAX) disparar("simTrOver");
            // depois de um trip, quando a turbina para fica pronta a arrancar outra vez (sem carregar em Repor)
            if (disparada && rpm == 0) {
                disparada = false;
                travagem = false;
                motivo = null;
                avisar(texto("simTurbStopped"), false);
            }
        }
        if (aviso != null && System.currentTimeMillis() - avisoDesde > 7000) aviso = null;
        redesenhar.run();
    }

    private void disparar(String chave) {
        disparada = true;
        sincronizada = false;
        valvula = 0;
        // num trip da turbina as válvulas de isolamento fecham (como no jogo)
        isol1 = false;
        isol2 = false;
        motivo = chave;
        avisar(texto(chave), true);
    }

    private void avisar(String s, boolean grave) {
        aviso = s;
        avisoGrave = grave;
        avisoDesde = System.currentTimeMillis();
    }

    // ---- alarmes do painel do gerador ----
    boolean alFreq()   { return selTg && temTensao() && !sincronizada && Math.abs(frequencia() - REDE_HZ) > DF_SYNC; }

    // a frequência mede-se pela tensão do gerador: sem excitação não há tensão e o medidor fica a 0 (como no jogo)
    boolean temTensao() { return rpm > 0 && tensao() > 1.0; }
    boolean alUnderV() { return rpm > 2700 && tensao() < REDE_KV - 1.25; }
    boolean alOverV()  { return tensao() > REDE_KV + 1.5; }
    boolean separadoresBaixos() { return pressaoSeparadores() < 6.5; }
    boolean alExcHi()  { return excitacao > 92; }
    boolean alLoF()    { return sincronizada && (excitacao < 30 || !releExcitacao); }
    boolean lowRpm()   { return rpm > 0 && rpm < RPM_NOMINAL - 50; }
    boolean speedOk()  { return Math.abs(rpm - RPM_NOMINAL) <= 50; }

    // Synchronize TG-5: só com a TG-5 e o sincronoscópio selecionados; fora de fase ou com tensão
    // diferente da rede, a proteção dispara a turbina
    private void sincronizar() {
        if (sincronizada) return;
        if (disparada) { avisar(texto("simTrReset").replace("%s", texto("simReset")), false); return; }
        if (!selTg || !selScope) { avisar(texto("simTurbSelect"), false); return; }
        if (rpm < 2850) { avisar(texto("simTurbSlow"), false); return; }
        boolean emFase = Math.abs(frequencia() - REDE_HZ) <= DF_SYNC && Math.abs(fase) <= FASE_SYNC;
        boolean tensaoOk = Math.abs(tensao() - REDE_KV) <= DV_SYNC;
        if (!emFase || !tensaoOk) { disparar("simTrSync"); return; }
        sincronizada = true;
        avisar(texto("simTurbSynced"), false);
    }

    // Generator Desynchronization & Rundown: sai da rede e a turbina para devagar.
    // Ao sair da rede a válvula passa logo para o vapor de vazio (senão a turbina dispararia por aceleração)
    // e depois vai fechando aos poucos
    private void dessincronizar() {
        if (rpm == 0 && !sincronizada) return;
        if (sincronizada) {
            sincronizada = false;
            double porPercento = K_VAPOR * isolamentosAbertos() / 2.0 * (pressao / P_NOMINAL);
            if (porPercento > 0) valvula = Math.min(valvula, (K_ATRITO * RPM_NOMINAL + ATRITO_FIXO) / porPercento);
        }
        rundown = true;
        avisar(texto("simTurbDesynced"), false);
    }

    private void mudarValvula(double d) {
        if (disparada) { avisar(texto("simTrReset").replace("%s", texto("simReset")), false); return; }
        rundown = false;                                      // mexer na válvula cancela o rundown
        valvula = Math.max(0, Math.min(100, Math.round((valvula + d) * 10) / 10.0));
    }

    private void mudarExcitacao(double d) {
        excitacao = Math.max(0, Math.min(100, Math.round((excitacao + d) * 10) / 10.0));
    }

    // ===================== COMANDOS NA CONSOLA =====================
    // os comandos estão desenhados na consola (como no jogo) e clicam-se lá:
    //  manípulos (Steam Inlet Valve, Adjust Excitation): lado esquerdo baixa, lado direito sobe (manter carregado repete)
    //  Valve Precision: verde = fino (0,1 %), vermelho = grosso (1 %)
    private final Map<String, Rectangle> zonas = new java.util.LinkedHashMap<>();
    private boolean precisaoFina = true;
    private int dirValvula, dirExcitacao;              // -1 / 0 / +1: para onde o manípulo está rodado
    private final Timer repetir = new Timer(150, e -> repetirAcao());
    private String zonaCarregada;
    private PainelCalculadora.Botao btRepor;
    private PainelCalculadora.Estilo est;
    private final JLabel lblDica = new JLabel();

    JPanel controlos() {
        btRepor = new PainelCalculadora.Botao(true);
        btRepor.setFocusable(false);
        btRepor.addActionListener(e -> {
            // com a turbina disparada, o Repor só tira o trip (ela continua a abrandar); senão põe tudo do início
            if (disparada) { disparada = false; motivo = null; aviso = null; } else repor();
            redesenhar.run();
        });
        repetir.setInitialDelay(400);
        JPanel p = new JPanel(new BorderLayout(14, 0));
        p.setOpaque(false);
        p.add(btRepor, BorderLayout.WEST);
        p.add(lblDica, BorderLayout.CENTER);
        return p;
    }

    void setTextos(Map<String, String> t) {
        this.tx = t;
        if (btRepor != null) btRepor.setText(t.get("simReset"));
        lblDica.setText("<html>" + t.get("simTurbHint") + "</html>");
    }

    private String texto(String chave) {
        String s = tx == null ? null : tx.get(chave);
        return s == null ? chave : s;
    }

    void pintar(Font negrito, PainelCalculadora.Estilo e) {
        this.est = e;
        if (btRepor == null) return;
        btRepor.setFont(negrito);
        btRepor.setBackground(PainelCalculadora.misturar(e.campo, e.texto, 0.10f));
        btRepor.setForeground(e.texto);
        btRepor.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        lblDica.setFont(new Font(e.fonte, Font.PLAIN, e.tamanho - 1));
        lblDica.setForeground(PainelCalculadora.misturar(e.texto, e.fundo, 0.3f));
    }

    boolean sobre(int x, int y) {
        for (Rectangle r : zonas.values()) if (r.contains(x, y)) return true;
        return false;
    }

    void pressionar(int x, int y) {
        String id = null;
        for (Map.Entry<String, Rectangle> e : zonas.entrySet()) if (e.getValue().contains(x, y)) id = e.getKey();
        if (id == null) return;
        switch (id) {
            case "emerg":
                // Emergency Turbine Unloading: tira a turbina da rede e para-a logo
                if (!disparada && rpm > 0) { disparar("simTrManual"); travagem = true; }
                break;
            case "desync": dessincronizar(); break;
            case "prec_fina": precisaoFina = true; break;
            case "prec_grossa": precisaoFina = false; break;
            case "iso1": isol1 = !isol1; break;
            case "iso2": isol2 = !isol2; break;
            case "releExc": releExcitacao = !releExcitacao; break;
            case "selTg": selTg = !selTg; if (!selTg) fase = 0; break;
            case "scope": selScope = !selScope; if (!selScope) fase = 0; break;
            case "desel": selTg = selScope = false; fase = 0; break;
            case "sync":
                // rodar outra vez desliga o SYNC: a turbina sai da rede com o vapor como estava
                if (sincronizada) sincronizada = false; else sincronizar();
                break;
            default:                                           // manípulos que se mantêm rodados
                zonaCarregada = id;
                repetirAcao();
                repetir.restart();
        }
        redesenhar.run();
    }

    void largar() {
        repetir.stop();
        zonaCarregada = null;
        dirValvula = dirExcitacao = 0;
        redesenhar.run();
    }

    private void repetirAcao() {
        if (zonaCarregada == null) return;
        double passoV = precisaoFina ? 0.1 : 1;
        switch (zonaCarregada) {
            case "valv-": dirValvula = -1; mudarValvula(-passoV); break;
            case "valv+": dirValvula = 1; mudarValvula(passoV); break;
            case "exc-": dirExcitacao = -1; mudarExcitacao(precisaoFina ? -0.5 : -2); break;
            case "exc+": dirExcitacao = 1; mudarExcitacao(precisaoFina ? 0.5 : 2); break;
            default:
        }
        redesenhar.run();
    }

    // ===================== DESENHO (painel vertical cinzento + consola azul da Unit 3) =====================
    private Graphics2D g;
    private double esc, ox, oy;
    private String fonte = "SansSerif";

    private int X(double x) { return (int) Math.round(ox + x * esc); }
    private int Y(double y) { return (int) Math.round(oy + y * esc); }
    private int S(double v) { return (int) Math.max(1, Math.round(v * esc)); }

    private static final Color PAREDE = new Color(178, 180, 176), PAREDE_ESCURA = new Color(160, 162, 158);
    private static final Color CONSOLA = new Color(68, 112, 152), CONSOLA_FRENTE = new Color(52, 90, 126);
    private static final Color AMARELO = new Color(255, 214, 10), CREME = new Color(232, 224, 196);
    private static final Color FACE = new Color(246, 244, 236), PRETO = new Color(26, 26, 28);
    private static final Color TILE_OFF = new Color(206, 202, 186), TILE_ON = new Color(255, 236, 206);
    private static final Color ALARME_ON = new Color(232, 168, 0), ALARME_OFF = new Color(214, 212, 206);
    private static final Color VERDE = new Color(34, 220, 110), VERDE_OFF = new Color(20, 80, 50);
    private static final Color VERMELHO = new Color(230, 30, 30), VERMELHO_OFF = new Color(90, 25, 25);
    private static final Color LARANJA = new Color(255, 120, 30);

    private void zona(String id, double x, double y, double w, double h) {
        zonas.put(id, new Rectangle(X(x), Y(y), S(w), S(h)));
    }

    void desenhar(Graphics2D g2, int w, int h) {
        this.g = g2;
        if (est != null) fonte = est.fonte;
        zonas.clear();
        esc = Math.min((w - 16) / 1000.0, (h - 16) / 600.0);
        ox = (w - 1000 * esc) / 2;
        oy = (h - 600 * esc) / 2;

        // painel vertical (cinzento) e consola (azul) com a aresta da frente mais escura
        g.setColor(PAREDE);
        g.fill(new RoundRectangle2D.Double(X(0), Y(0), S(1000), S(340), S(10), S(10)));
        g.setColor(PAREDE_ESCURA);
        g.fillRect(X(498), Y(0), S(4), S(340));
        g.setColor(CONSOLA);
        g.fill(new RoundRectangle2D.Double(X(0), Y(345), S(1000), S(255), S(10), S(10)));
        g.setColor(CONSOLA_FRENTE);
        g.fillRect(X(0), Y(585), S(1000), S(15));
        g.setColor(CONSOLA_FRENTE);
        g.fillRect(X(497), Y(345), S(6), S(240));

        desenharTurbina();
        desenharGerador();

        // aviso no topo (trip a vermelho, informação a laranja)
        if (aviso != null) {
            g.setFont(new Font(fonte, Font.BOLD, Math.max(12, S(17))));
            FontMetrics fm = g.getFontMetrics();
            int pw = Math.min(fm.stringWidth(aviso) + 24, w - 16), ph = fm.getHeight() + 12;
            int px = Math.max(8, (w - pw) / 2), py = 8;
            g.setColor(avisoGrave ? new Color(185, 28, 28) : new Color(194, 120, 3));
            g.fill(new RoundRectangle2D.Float(px, py, pw, ph, 10, 10));
            g.setColor(Color.WHITE);
            g.drawString(aviso, px + 12, py + 6 + fm.getAscent());
        }
    }

    // ---------------- TURBINA ----------------
    private void desenharTurbina() {
        conta(20, 22, 160);
        escala(200, 22, "Inlet Pressure", "kPa", pressaoEntrada, 0, 800, 200, -1);
        escala(200, 64, "Acceleration", "α", alfa, -400, 400, 200, ALFA_MAX);
        escala(200, 106, "БС11,12 Pressure", "MPa", pressaoSeparadores(), 0, 8, 200, -1);
        g.setFont(letra(Font.BOLD, 12));
        g.setColor(separadoresBaixos() ? VERMELHO : PRETO);
        g.drawString(String.format("%.0f rpm   ·   %+.0f α   ·   %.2f MPa", rpm, alfa, pressaoSeparadores()), X(240), Y(160));

        String[] nomes = {"Low RPM", "Correct Speed", "Sufficient Pressure", "Steam Isolation"};
        boolean[] on = {lowRpm(), speedOk(), pressao >= P_SUFICIENTE, !isol1 && !isol2};
        for (int i = 0; i < 4; i++) tile(205 + i * 70, 178, 62, 44, nomes[i], on[i]);
        alarme(30, 245, 200, 56, disparada ? "TURBINE TRIP — " + texto(motivo) : "TURBINE TRIP", disparada, VERMELHO);
        // potência que a turbina está a dar à rede (como o "TG-5 Output" do jogo)
        saida(245, 240, 235, 66, "TG-5 Output", mw);

        // consola
        tampa(25, 362, 82, 58, true, "Emergency Turbine Unloading", "emerg");
        manipulo(135, 360, "Steam Inlet Valve", dirValvula, "valv");
        indicador(232, 352, "Valve Position Indicator", valvula);
        tampa(400, 362, 80, 58, false, "Generator Desynchronization & Rundown", "desync");

        // Valve Precision: verde fino, vermelho grosso
        quadrado(40, 480, VERDE, precisaoFina, "prec_fina");
        quadrado(85, 480, VERMELHO, !precisaoFina, "prec_grossa");
        placa(80, 520, "Valve Precision", 9);
        g.setFont(letra(Font.BOLD, 10));
        g.setColor(Color.WHITE);
        String passo = precisaoFina ? "± 0.1 %" : "± 1 %";
        g.drawString(passo, X(80) - g.getFontMetrics().stringWidth(passo) / 2, Y(470));

        alavanca(205, 452, "Isolation Valve 1", isol1, "iso1");
        alavanca(335, 452, "Isolation Valve 2", isol2, "iso2");
    }

    // ---------------- GERADOR ----------------
    private void desenharGerador() {
        String[] al = {"TG-5 Frequency Difference", "TG-5 Loss Of Field", "TG-5 Overvoltage", "TG-5 Excitation Voltage Too High", "TG-5 Undervoltage"};
        boolean[] on = {alFreq(), alLoF(), alOverV(), alExcHi(), alUnderV()};
        for (int i = 0; i < al.length; i++) alarme(515 + i * 95, 14, 90, 42, al[i], on[i], ALARME_ON);

        nixie(520, 70, temTensao() ? String.format("%04d", (int) Math.round(frequencia() * 100)) : "0000");
        sincronoscopio(815, 70, 140);

        escala(520, 158, "TG-5 Power", "MW", mw, 0, 600, 175, -1);
        escala(520, 194, "TG-5 Voltage", "kV", tensao(), 0, 25, 175, -1);
        escala(520, 230, "Power Grid Voltage", "kV", REDE_KV, 0, 25, 175, -1);
        escala(520, 266, "Field Winding Current", "kA", correnteCampo(), 0, 4, 175, 3.8);
        escala(520, 302, "Excitation Voltage", "V", tensaoExcitacao(), 0, 600, 175, -1);

        // consola: mímico com o gerador (linhas amarelas)
        g.setColor(AMARELO);
        g.setStroke(new BasicStroke(S(3.5), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(X(560), Y(552), X(985), Y(552));
        g.drawLine(X(985), Y(552), X(978), Y(546));
        g.drawLine(X(985), Y(552), X(978), Y(558));
        g.setColor(CONSOLA);
        g.fill(new Ellipse2D.Double(X(838), Y(530), S(44), S(44)));
        g.setColor(AMARELO);
        g.draw(new Ellipse2D.Double(X(838), Y(530), S(44), S(44)));
        g.setFont(letra(Font.BOLD, 22));
        g.drawString("~", X(860) - g.getFontMetrics().stringWidth("~") / 2, Y(560));

        // Exciter Relay (pega vermelha, como no jogo): vertical = fechado
        rodar(520, 368, 78, "Exciter Relay", releExcitacao ? 0 : 90, new Color(200, 30, 30), "releExc");
        // luz amarela quadrada: excitação a chegar ao gerador
        g.setColor(releExcitacao && excitacao > 0 ? AMARELO : new Color(110, 100, 40));
        g.fillRect(X(545), Y(478), S(28), S(20));
        rodar(612, 360, 92, "Adjust Excitation", dirExcitacao * 40, new Color(214, 170, 30), "exc");
        g.setFont(letra(Font.BOLD, 11));
        g.setColor(Color.WHITE);
        String ex = String.format("%.1f %%", excitacao);
        g.drawString(ex, X(658) - g.getFontMetrics().stringWidth(ex) / 2, Y(486));

        botaoRedondo(745, 400, 18, new Color(205, 30, 30), "Select TG-5", "selTg");
        luzRedonda(745, 365, selTg ? LARANJA : new Color(90, 60, 40));
        botaoRedondo(745, 500, 15, new Color(90, 92, 96), "Deselect Generators", "desel");

        rodar(795, 368, 74, "Select Synchroscope", selScope ? 90 : 0, PRETO, "scope");
        rodar(888, 378, 74, "Synchronize TG-5", sincronizada ? 90 : 0, PRETO, "sync");
        luzRedonda(905, 362, sincronizada ? VERDE : VERDE_OFF);
        luzRedonda(945, 362, !sincronizada ? VERMELHO : VERMELHO_OFF);
    }

    private Font letra(int estilo, double tam) { return new Font(fonte, estilo, Math.max(7, S(tam))); }

    // etiqueta branca com texto preto (como as placas do jogo)
    private void placa(double cx, double cy, String s, double tam) {
        g.setFont(letra(Font.BOLD, tam));
        FontMetrics fm = g.getFontMetrics();
        int pw = fm.stringWidth(s) + S(10), ph = fm.getHeight();
        g.setColor(new Color(240, 240, 236));
        g.fillRect(X(cx) - pw / 2, Y(cy) - ph / 2, pw, ph);
        g.setColor(PRETO);
        g.drawString(s, X(cx) - fm.stringWidth(s) / 2, Y(cy) - ph / 2 + fm.getAscent());
    }

    // placa encostada à direita (nome à esquerda das escalas)
    private void placaDireita(double xFim, double cy, String s, double tam) {
        g.setFont(letra(Font.BOLD, tam));
        FontMetrics fm = g.getFontMetrics();
        int pw = fm.stringWidth(s) + S(8), ph = fm.getHeight();
        g.setColor(new Color(240, 240, 236));
        g.fillRect(X(xFim) - pw, Y(cy) - ph / 2, pw, ph);
        g.setColor(PRETO);
        g.drawString(s, X(xFim) - pw + S(4), Y(cy) - ph / 2 + fm.getAscent());
    }

    // conta-rotações: caixa cinzenta clara, mostrador 0..40 (×100 об/мин) com a linha vermelha a partir das 33
    private void conta(double x, double y, double lado) {
        g.setColor(new Color(214, 214, 210));
        g.fill(new RoundRectangle2D.Double(X(x), Y(y), S(lado), S(lado), S(18), S(18)));
        double cx = x + lado / 2, cy = y + lado / 2, r = lado / 2 - 12;
        g.setColor(FACE);
        g.fill(new Ellipse2D.Double(X(cx - r), Y(cy - r), S(2 * r), S(2 * r)));
        double a0 = 225, varre = 270;
        g.setColor(VERMELHO);
        g.setStroke(new BasicStroke(S(5)));
        g.draw(new Arc2D.Double(X(cx - r + 7), Y(cy - r + 7), S(2 * r - 14), S(2 * r - 14), a0 - varre * 33 / 40.0, -varre * 7 / 40.0, Arc2D.OPEN));
        g.setFont(letra(Font.PLAIN, 11));
        FontMetrics fm = g.getFontMetrics();
        for (int v = 0; v <= 40; v++) {
            double a = Math.toRadians(a0 - varre * v / 40.0);
            double ri = v % 5 == 0 ? r - 11 : r - 6;
            g.setColor(PRETO);
            g.setStroke(new BasicStroke(v % 5 == 0 ? S(1.8) : 1f));
            g.drawLine(X(cx + Math.cos(a) * (r - 2)), Y(cy - Math.sin(a) * (r - 2)), X(cx + Math.cos(a) * ri), Y(cy - Math.sin(a) * ri));
            if (v % 10 == 0) {
                String s = String.valueOf(v);
                g.drawString(s, X(cx + Math.cos(a) * (r - 22)) - fm.stringWidth(s) / 2, Y(cy - Math.sin(a) * (r - 22)) + fm.getAscent() / 2 - 1);
            }
        }
        g.setFont(letra(Font.PLAIN, 9));
        fm = g.getFontMetrics();
        g.drawString("× 100", X(cx) - fm.stringWidth("× 100") / 2, Y(cy + r * 0.38));
        g.drawString("об/мин", X(cx) - fm.stringWidth("об/мин") / 2, Y(cy + r * 0.52));
        ponteiro(cx, cy, r - 8, a0 - varre * Math.min(41, rpm / 100.0) / 40.0);
    }

    private void ponteiro(double cx, double cy, double comp, double anguloGraus) {
        double a = Math.toRadians(anguloGraus);
        g.setColor(PRETO);
        g.setStroke(new BasicStroke(S(2.5), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(X(cx), Y(cy), X(cx + Math.cos(a) * comp), Y(cy - Math.sin(a) * comp));
        g.fill(new Ellipse2D.Double(X(cx - 4), Y(cy - 4), S(8), S(8)));
    }

    // indicador de faixa do jogo: placa com o nome à esquerda, carimbo laranja, escala branca e cursor laranja
    private void escala(double x, double y, String nome, String un, double v, double min, double max, double largura, double limite) {
        double h = 32;
        double sx = x + 75, sw = largura + 5;
        placaDireita(sx - 4, y + h / 2, nome, 8);
        g.setColor(new Color(236, 236, 232));
        g.fillRect(X(sx), Y(y), S(sw + 10), S(h));
        g.setColor(new Color(150, 150, 146));
        g.drawRect(X(sx), Y(y), S(sw + 10), S(h));
        // carimbo laranja com a unidade
        g.setColor(LARANJA);
        g.drawRect(X(sx + 3), Y(y + 4), S(24), S(h - 8));
        g.setFont(letra(Font.BOLD, 10));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(un, X(sx + 15) - fm.stringWidth(un) / 2, Y(y + h / 2) + fm.getAscent() / 2 - 1);
        double tx0 = sx + 32, tw = sw - 30;
        g.setFont(letra(Font.PLAIN, 8));
        fm = g.getFontMetrics();
        g.setColor(PRETO);
        int div = divisoes(max - min);
        for (int i = 0; i <= div; i++) {
            double xv = tx0 + tw * i / div;
            double val = min + (max - min) * i / div;
            String s = Math.abs(val - Math.round(val)) < 1e-9 ? String.valueOf(Math.round(val)) : String.valueOf(val);
            g.drawString(s, X(xv) - fm.stringWidth(s) / 2, Y(y + 10));
        }
        for (int i = 0; i <= div * 5; i++) {
            double xv = tx0 + tw * i / (div * 5.0);
            g.drawLine(X(xv), Y(y + 13), X(xv), Y(y + (i % 5 == 0 ? 19 : 16)));
        }
        if (limite >= 0) {                                   // linha vermelha do limite
            double xl = tx0 + tw * (limite - min) / (max - min);
            g.setColor(VERMELHO);
            g.fillRect(X(xl), Y(y + 12), S(tx0 + tw - xl), S(4));
        }
        g.setColor(PRETO);
        g.fillRect(X(tx0), Y(y + 20), S(tw), S(7));
        double frac = Math.max(0, Math.min(1, (v - min) / (max - min)));
        g.setColor(limite >= 0 && v > limite ? VERMELHO : LARANJA);
        g.fillRect(X(tx0 + tw * frac - 3), Y(y + 18), S(6), S(11));
    }

    // mostrador digital da potência (MWe), em verde quando a turbina está a dar energia à rede
    private void saida(double x, double y, double w, double h, String nome, double mwe) {
        g.setColor(new Color(232, 230, 224));
        g.fillRect(X(x), Y(y), S(w), S(h));
        g.setColor(PRETO);
        g.fill(new RoundRectangle2D.Double(X(x + 8), Y(y + 6), S(w - 16), S(h - 26), S(6), S(6)));
        String v = String.format("%4d", (int) Math.round(Math.max(0, mwe)));
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, Math.max(10, S(28))));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(mwe > 0.5 ? new Color(60, 230, 120) : new Color(90, 90, 90));
        int bx = X(x + w - 70);
        g.drawString(v, bx - fm.stringWidth(v), Y(y + 6 + (h - 26) / 2) + fm.getAscent() / 2 - S(3));
        g.setFont(letra(Font.BOLD, 13));
        g.drawString("MWe", bx + S(8), Y(y + 6 + (h - 26) / 2) + g.getFontMetrics().getAscent() / 2 - S(2));
        placa(x + w / 2, y + h - 9, nome, 9);
    }

    // nº de divisões da escala com números "redondos": 0..25 → 0, 5, 10, 15, 20, 25 (o 20 kV aparece)
    private static int divisoes(double amplitude) {
        for (int n : new int[]{5, 6, 4, 8, 10}) {
            double passo = amplitude / n;
            for (double bom : new double[]{0.5, 1, 2, 5, 10, 20, 50, 100, 150, 200, 250})
                if (Math.abs(passo - bom) < 1e-9) return n;
        }
        return 4;
    }

    // quadrado do painel (Low RPM, Correct Speed…): creme apagado, quase branco quando aceso
    private void tile(double x, double y, double w, double h, String s, boolean aceso) {
        g.setColor(new Color(150, 150, 146));
        g.fillRect(X(x - 3), Y(y - 3), S(w + 6), S(h + 6));
        if (aceso) {
            g.setColor(new Color(255, 170, 90, 90));
            g.fill(new RoundRectangle2D.Double(X(x - 7), Y(y - 7), S(w + 14), S(h + 14), S(10), S(10)));
        }
        g.setColor(aceso ? TILE_ON : TILE_OFF);
        g.fillRect(X(x), Y(y), S(w), S(h));
        g.setColor(new Color(50, 50, 50));
        textoCaixa(s, x, y, w, h, 9);
    }

    // quadrado de alarme (amarelo do jogo quando aceso)
    private void alarme(double x, double y, double w, double h, String s, boolean aceso, Color cor) {
        g.setColor(aceso ? cor : ALARME_OFF);
        g.fillRect(X(x), Y(y), S(w), S(h));
        g.setColor(new Color(150, 150, 146));
        g.drawRect(X(x), Y(y), S(w), S(h));
        g.setColor(aceso && cor == VERMELHO ? Color.WHITE : new Color(50, 50, 50));
        textoCaixa(s, x, y, w, h, 8.5);
    }

    private void textoCaixa(String s, double x, double y, double w, double h, double tam) {
        g.setFont(letra(Font.BOLD, tam));
        FontMetrics fm = g.getFontMetrics();
        List<String> linhas = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        for (String p : s.split(" ")) {
            String teste = atual.length() == 0 ? p : atual + " " + p;
            if (fm.stringWidth(teste) > S(w - 6) && atual.length() > 0) { linhas.add(atual.toString()); atual = new StringBuilder(p); }
            else atual = new StringBuilder(teste);
        }
        linhas.add(atual.toString());
        int lh = fm.getHeight();
        int y0 = Y(y + h / 2) - lh * linhas.size() / 2 + fm.getAscent();
        for (int i = 0; i < linhas.size(); i++) {
            String l = linhas.get(i);
            g.drawString(l, X(x + w / 2) - fm.stringWidth(l) / 2, y0 + i * lh);
        }
    }

    // tampa transparente por cima de um botão (vermelho = emergência)
    private void tampa(double x, double y, double w, double h, boolean vermelho, String nome, String id) {
        g.setColor(new Color(225, 228, 232));
        g.fill(new RoundRectangle2D.Double(X(x), Y(y), S(w), S(h), S(8), S(8)));
        if (vermelho) {
            g.setColor(new Color(240, 110, 110));
            g.fill(new Ellipse2D.Double(X(x + w / 2 - 18), Y(y + h / 2 - 14), S(36), S(28)));
        }
        g.setColor(new Color(255, 255, 255, 120));
        g.fill(new RoundRectangle2D.Double(X(x + 4), Y(y + 4), S(w - 8), S(h / 3), S(6), S(6)));
        g.setColor(new Color(150, 156, 162));
        g.draw(new RoundRectangle2D.Double(X(x), Y(y), S(w), S(h), S(8), S(8)));
        g.setFont(letra(Font.BOLD, 8));
        FontMetrics fm = g.getFontMetrics();
        int pw = Math.max(fm.stringWidth(nome) + S(8), S(w));
        int px = X(x + w / 2) - pw / 2, py = Y(y + h + 4);
        if (fm.stringWidth(nome) > S(w + 20)) {                // nome comprido: duas linhas
            int corte = nome.lastIndexOf(' ', nome.length() / 2 + 6);
            String a = nome.substring(0, corte), b = nome.substring(corte + 1);
            pw = Math.max(fm.stringWidth(a), fm.stringWidth(b)) + S(8);
            px = X(x + w / 2) - pw / 2;
            g.setColor(vermelho ? new Color(240, 90, 90) : new Color(240, 240, 236));
            g.fillRect(px, py, pw, fm.getHeight() * 2);
            g.setColor(PRETO);
            g.drawString(a, X(x + w / 2) - fm.stringWidth(a) / 2, py + fm.getAscent());
            g.drawString(b, X(x + w / 2) - fm.stringWidth(b) / 2, py + fm.getHeight() + fm.getAscent());
        } else {
            g.setColor(vermelho ? new Color(240, 90, 90) : new Color(240, 240, 236));
            g.fillRect(px, py, pw, fm.getHeight());
            g.setColor(PRETO);
            g.drawString(nome, X(x + w / 2) - fm.stringWidth(nome) / 2, py + fm.getAscent());
        }
        zona(id, x, y, w, h);
    }

    // manípulo preto de alavanca (Steam Inlet Valve): esquerda fecha, direita abre
    private void manipulo(double x, double y, String nome, int dir, String id) {
        double w = 80, h = 62;
        g.setColor(new Color(40, 34, 32));
        g.fill(new RoundRectangle2D.Double(X(x), Y(y + 14), S(w), S(h - 18), S(6), S(6)));
        double cx = x + w / 2, cy = y + h / 2 + 4;
        double ang = Math.toRadians(90 - dir * 40);
        g.setColor(new Color(20, 18, 18));
        g.setStroke(new BasicStroke(S(13), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(X(cx), Y(cy), X(cx + Math.cos(ang) * 26), Y(cy - Math.sin(ang) * 26));
        g.fill(new Ellipse2D.Double(X(cx - 11), Y(cy - 11), S(22), S(22)));
        g.setColor(new Color(255, 255, 255, 140));
        g.setFont(letra(Font.BOLD, 13));
        g.drawString("−", X(x + 6), Y(y + h - 6));
        g.drawString("+", X(x + w - 14), Y(y + h - 6));
        placa(cx, y + h + 10, nome, 8);
        zona(id + "-", x, y, w / 2, h);
        zona(id + "+", x + w / 2, y, w / 2, h);
    }

    // indicador de ponteiro com caixa preta (Valve Position Indicator)
    private void indicador(double x, double y, String nome, double v) {
        double w = 140, h = 84;
        g.setColor(PRETO);
        g.fill(new RoundRectangle2D.Double(X(x), Y(y), S(w), S(h), S(8), S(8)));
        g.setColor(FACE);
        double cx = x + w / 2, cy = y + h - 16, r = 58;
        g.fillRect(X(x + 8), Y(y + 8), S(w - 16), S(h - 26));
        g.setColor(PRETO);
        g.setFont(letra(Font.PLAIN, 8));
        FontMetrics fm = g.getFontMetrics();
        for (int i = 0; i <= 10; i++) {
            double a = Math.toRadians(150 - 120 * i / 10.0);
            g.setStroke(new BasicStroke(1f));
            g.drawLine(X(cx + Math.cos(a) * (r - 3)), Y(cy - Math.sin(a) * (r - 3)), X(cx + Math.cos(a) * (r - (i % 5 == 0 ? 11 : 7))), Y(cy - Math.sin(a) * (r - (i % 5 == 0 ? 11 : 7))));
            if (i % 5 == 0) {
                String s = String.valueOf(i * 10);
                g.drawString(s, X(cx + Math.cos(a) * (r - 20)) - fm.stringWidth(s) / 2, Y(cy - Math.sin(a) * (r - 20)) + fm.getAscent() / 2);
            }
        }
        g.setStroke(new BasicStroke(1f));
        g.draw(new Arc2D.Double(X(cx - r + 3), Y(cy - r + 3), S(2 * r - 6), S(2 * r - 6), 30, 120, Arc2D.OPEN));
        g.drawString("%", X(cx) - fm.stringWidth("%") / 2, Y(cy - 16));
        ponteiro(cx, cy, r - 6, 150 - 120 * Math.max(0, Math.min(1, v / 100.0)));
        g.setFont(letra(Font.BOLD, 10));
        String s = String.format("%.1f %%", v);
        g.setColor(Color.WHITE);
        g.drawString(s, X(cx) - g.getFontMetrics().stringWidth(s) / 2, Y(y + h - 1));
        placa(cx, y + h + 10, nome, 8);
    }

    private void quadrado(double x, double y, Color cor, boolean ativo, String id) {
        Color c = ativo ? cor : cor.darker().darker();
        g.setColor(c);
        g.fillRect(X(x), Y(y), S(32), S(22));
        if (ativo) {
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(S(2)));
            g.drawRect(X(x), Y(y), S(32), S(22));
        }
        zona(id, x, y, 32, 22);
    }

    // válvula de isolamento: placa creme, luzes verdes (fechada) e vermelhas (aberta), alavanca preta
    private void alavanca(double x, double y, String nome, boolean aberta, String id) {
        double w = 112, h = 118;
        g.setColor(new Color(36, 34, 34));
        g.fillRect(X(x), Y(y), S(w), S(36));
        for (int i = 0; i < 4; i++) {
            // como no jogo: verde = fechada (vedada), vermelho = aberta
            luzRedonda(x + 14, y + 6 + i * 8, !aberta ? VERDE : VERDE_OFF, 6);
            luzRedonda(x + 34, y + 6 + i * 8, !aberta ? VERDE : VERDE_OFF, 6);
            luzRedonda(x + w - 34, y + 6 + i * 8, aberta ? VERMELHO : VERMELHO_OFF, 6);
            luzRedonda(x + w - 14, y + 6 + i * 8, aberta ? VERMELHO : VERMELHO_OFF, 6);
        }
        g.setColor(CREME);
        g.fillRect(X(x), Y(y + 36), S(w), S(h - 36));
        double cx = x + w / 2, cy = y + 84;
        double ang = Math.toRadians(aberta ? 90 : 135);
        g.setColor(new Color(220, 214, 190));
        g.setStroke(new BasicStroke(S(12), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(X(cx + 3), Y(cy), X(cx + 3 + Math.cos(ang) * 38), Y(cy - Math.sin(ang) * 38));
        g.setColor(PRETO);
        g.setStroke(new BasicStroke(S(9), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(X(cx), Y(cy), X(cx + Math.cos(ang) * 38), Y(cy - Math.sin(ang) * 38));
        g.fill(new Ellipse2D.Double(X(cx - 17), Y(cy - 17), S(34), S(34)));
        placa(cx, y + h + 9, nome, 8);
        zona(id, x, y, w, h);
    }

    // comutador rotativo numa placa creme (Adjust Excitation, Select Synchroscope, Synchronize TG-5)
    private void rodar(double x, double y, double lado, String nome, double graus, Color borda, String id) {
        g.setColor(CREME);
        g.fillRect(X(x), Y(y), S(lado), S(lado));
        g.setColor(new Color(170, 164, 140));
        g.drawRect(X(x), Y(y), S(lado), S(lado));
        double cx = x + lado / 2, cy = y + lado / 2;
        double ang = Math.toRadians(90 - graus);
        double comp = lado * 0.42;
        java.awt.geom.AffineTransform at = g.getTransform();
        g.rotate(-ang + Math.PI / 2, X(cx), Y(cy));
        g.setColor(borda);
        g.fill(new RoundRectangle2D.Double(X(cx - 9), Y(cy - comp), S(18), S(2 * comp), S(8), S(8)));
        g.setColor(PRETO);
        g.fill(new RoundRectangle2D.Double(X(cx - 6), Y(cy - comp + 2), S(13), S(2 * comp - 4), S(8), S(8)));
        g.setTransform(at);
        g.setColor(PRETO);
        g.fill(new Ellipse2D.Double(X(cx - lado * 0.22), Y(cy - lado * 0.22), S(lado * 0.44), S(lado * 0.44)));
        placa(cx, y + lado + 10, nome, 8);
        if (id.equals("exc")) {
            g.setColor(new Color(110, 100, 70));
            g.setFont(letra(Font.BOLD, 12));
            g.drawString("−", X(x + 5), Y(y + lado - 6));
            g.drawString("+", X(x + lado - 13), Y(y + lado - 6));
            zona("exc-", x, y, lado / 2, lado);
            zona("exc+", x + lado / 2, y, lado / 2, lado);
        } else zona(id, x, y, lado, lado);
    }

    private void botaoRedondo(double cx, double cy, double r, Color cor, String nome, String id) {
        g.setColor(new Color(150, 156, 160));
        g.fill(new Ellipse2D.Double(X(cx - r - 5), Y(cy - r - 5), S(2 * r + 10), S(2 * r + 10)));
        g.setColor(cor);
        g.fill(new Ellipse2D.Double(X(cx - r), Y(cy - r), S(2 * r), S(2 * r)));
        g.setColor(new Color(255, 255, 255, 70));
        g.fill(new Ellipse2D.Double(X(cx - r * 0.6), Y(cy - r * 0.8), S(r), S(r * 0.6)));
        placa(cx, cy + r + 16, nome, 8);
        zona(id, cx - r - 5, cy - r - 5, 2 * r + 10, 2 * r + 10);
    }

    private void luzRedonda(double cx, double cy, Color c) { luzRedonda(cx, cy, c, 8); }

    private void luzRedonda(double cx, double cy, Color c, double r) {
        g.setColor(c);
        g.fill(new Ellipse2D.Double(X(cx - r / 2), Y(cy - r / 2), S(r), S(r)));
    }

    // mostrador de números a laranja (tubos nixie): 4 algarismos, como no jogo (4988 = 49,88 Hz)
    private void nixie(double x, double y, String valor) {
        double w = 230, h = 64;
        g.setColor(new Color(232, 230, 224));
        g.fillRect(X(x), Y(y), S(w), S(h));
        g.setColor(PRETO);
        g.fill(new RoundRectangle2D.Double(X(x + 16), Y(y + 10), S(w - 32), S(h - 20), S(6), S(6)));
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, Math.max(10, S(36))));
        FontMetrics fm = g.getFontMetrics();
        String esp = String.join(" ", valor.split(""));
        g.setColor(new Color(255, 110, 20));
        g.drawString(esp, X(x + w / 2) - fm.stringWidth(esp) / 2, Y(y + h / 2) + fm.getAscent() / 2 - S(5));
        placa(x + w / 2, y + h + 12, "TG-5 Frequency", 9);
    }

    // sincronoscópio: caixa preta quadrada; o ponteiro roda para FASTER / SLOWER
    private void sincronoscopio(double x, double y, double lado) {
        g.setColor(PRETO);
        g.fillRect(X(x), Y(y), S(lado), S(lado));
        double cx = x + lado / 2, cy = y + lado / 2, r = lado / 2 - 12;
        g.setColor(FACE);
        g.fillRect(X(x + 10), Y(y + 10), S(lado - 20), S(lado - 20));
        g.setColor(new Color(34, 197, 94, 80));                   // zona onde se pode sincronizar
        g.fill(new Arc2D.Double(X(cx - r), Y(cy - r), S(2 * r), S(2 * r), 90 - FASE_SYNC, 2 * FASE_SYNC, Arc2D.PIE));
        g.setColor(PRETO);
        g.setStroke(new BasicStroke(1f));
        g.draw(new Arc2D.Double(X(cx - r + 6), Y(cy - r + 6), S(2 * r - 12), S(2 * r - 12), 30, 120, Arc2D.OPEN));
        g.setFont(letra(Font.BOLD, 7));
        FontMetrics fm = g.getFontMetrics();
        g.drawString("SLOWER", X(cx - r * 0.95), Y(cy - r * 0.35));
        g.drawString("FASTER", X(cx + r * 0.95) - fm.stringWidth("FASTER"), Y(cy - r * 0.35));
        g.drawString("SYNCHROSCOPE", X(cx) - fm.stringWidth("SYNCHROSCOPE") / 2, Y(cy + r * 0.55));
        g.setColor(VERMELHO);
        g.setFont(letra(Font.BOLD, 14));
        g.drawString("И", X(cx) - g.getFontMetrics().stringWidth("И") / 2, Y(cy + 5));
        boolean ativo = selTg && selScope && temTensao();      // o sincronoscópio também precisa de tensão
        double ang = sincronizada ? 90 : ativo ? 90 - fase : 270;
        double a = Math.toRadians(ang);
        g.setColor(ativo || sincronizada ? PRETO : new Color(150, 150, 150));
        g.setStroke(new BasicStroke(S(2.5), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(X(cx), Y(cy), X(cx + Math.cos(a) * (r - 4)), Y(cy - Math.sin(a) * (r - 4)));
        placa(cx, y + lado + 12, "Synchroscope", 9);
    }
}
