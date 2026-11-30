import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import javax.swing.*;

// Ecrã de carregamento: aparece logo ao abrir a app, com o logótipo e uma barra de progresso,
// e fecha quando a janela principal está pronta (ou antes do ecrã de boas-vindas do primeiro arranque).
public class EcraCarregamento extends JWindow {

    private static EcraCarregamento atual;

    private static final int LARGURA = 480, ALTURA = 300;
    private static final Color FUNDO_CIMA = new Color(22, 30, 52), FUNDO_BAIXO = new Color(10, 14, 26);
    private static final Color DOURADO = new Color(255, 196, 46), TEXTO = new Color(236, 240, 246);

    private final Image logotipo;
    private final String versao;
    private int progresso = 0;               // 0 a 100

    private EcraCarregamento(String versao) {
        this.versao = versao;
        Image logo = carregar("icon.png");      // o logótipo (desenhado pelo autor); sem ele, o "U3" em texto
        this.logotipo = logo != null ? logo : iconeTexto(260);

        JComponent desenho = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                desenhar((Graphics2D) g);
            }
        };
        setContentPane(desenho);
        setSize(LARGURA, ALTURA);
        setLocationRelativeTo(null);
        try {
            setShape(new RoundRectangle2D.Double(0, 0, LARGURA, ALTURA, 28, 28));   // cantos redondos
        } catch (UnsupportedOperationException ignorado) {
            // sistemas sem janelas com forma: fica retangular
        }
        Plataforma.definirIcones(this, icones());   // no Mac também põe o ícone no Dock
    }

    // ===================== LOGÓTIPO SÓ COM TEXTO =====================
    // círculo escuro com contorno dourado e "U3" (Unidade 3) — serve de ícone da janela e da barra de tarefas
    public static Image iconeTexto(int lado) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(lado, lado, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(new Color(22, 22, 22));
        g.fillOval(0, 0, lado, lado);
        float borda = Math.max(1.5f, lado * 0.06f);
        g.setColor(DOURADO);
        g.setStroke(new BasicStroke(borda));
        g.draw(new java.awt.geom.Ellipse2D.Float(borda / 2, borda / 2, lado - borda, lado - borda));
        Font f = new Font(Plataforma.fonte("Segoe UI"), Font.BOLD, Math.round(lado * 0.42f));
        if (f.getFamily().equals("Dialog")) f = new Font(Font.SANS_SERIF, Font.BOLD, Math.round(lado * 0.42f));
        g.setFont(f);
        FontMetrics fm = g.getFontMetrics();
        String txt = "U3";
        g.drawString(txt, (lado - fm.stringWidth(txt)) / 2f, (lado - fm.getHeight()) / 2f + fm.getAscent());
        g.dispose();
        return img;
    }

    // o ícone da janela em vários tamanhos (o Windows escolhe o melhor para a barra de tarefas e o Alt+Tab):
    // o logótipo do icon.png; se não existir, o "U3" em texto
    public static java.util.List<Image> icones() {
        java.util.List<Image> l = new java.util.ArrayList<>();
        Image logo = carregar("icon.png");
        for (int t : new int[]{16, 20, 24, 32, 40, 48, 64, 128, 256})
            l.add(logo != null ? reduzir(logo, t) : iconeTexto(t));
        return l;
    }

    private static Image reduzir(Image img, int lado) {
        java.awt.image.BufferedImage r = new java.awt.image.BufferedImage(lado, lado, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = r.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        int iw = img.getWidth(null), ih = img.getHeight(null);
        double esc = Math.min((double) lado / iw, (double) lado / ih);
        int w = (int) Math.round(iw * esc), h = (int) Math.round(ih * esc);
        g.drawImage(img, (lado - w) / 2, (lado - h) / 2, w, h, null);
        g.dispose();
        return r;
    }

    // ===================== USO A PARTIR DA APP =====================
    public static void abrir(String versao) {
        try {
            atual = new EcraCarregamento(versao);
            atual.setVisible(true);
            atual.getContentPane().paint(atual.getContentPane().getGraphics());
        } catch (HeadlessException e) {
            atual = null;
        }
    }

    // avança a barra; desenha já, porque a app está a carregar na mesma thread
    public static void progresso(int valor) {
        if (atual == null) return;
        atual.progresso = Math.max(atual.progresso, Math.min(100, valor));
        JComponent c = (JComponent) atual.getContentPane();
        c.paintImmediately(0, 0, c.getWidth(), c.getHeight());
    }

    public static void fechar() {
        if (atual == null) return;
        atual.setVisible(false);
        atual.dispose();
        atual = null;
    }

    // ===================== DESENHO =====================
    private void desenhar(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        int w = LARGURA, h = ALTURA;

        // fundo com degradê e um brilho dourado atrás do logótipo
        g2.setPaint(new GradientPaint(0, 0, FUNDO_CIMA, 0, h, FUNDO_BAIXO));
        g2.fillRect(0, 0, w, h);
        g2.setPaint(new RadialGradientPaint(w / 2f, 100, 150, new float[]{0f, 1f},
                new Color[]{new Color(255, 196, 46, 55), new Color(255, 196, 46, 0)}));
        g2.fillRect(0, 0, w, h);

        // logótipo
        // logótipo, sem deformar (cabe numa caixa de 130 x 130)
        if (logotipo != null) {
            int iw = logotipo.getWidth(null), ih = logotipo.getHeight(null);
            double esc = Math.min(130.0 / iw, 130.0 / ih);
            int lw = (int) Math.round(iw * esc), lh = (int) Math.round(ih * esc);
            g2.drawImage(logotipo, (w - lw) / 2, 22 + (130 - lh) / 2, lw, lh, null);
        }

        // nome e subtítulo
        // (letras da marca: "Unifild" em Boldonse e o subtítulo em Open Sans sublinhado, como no logo)
        g2.setColor(TEXTO);
        g2.setFont(Marca.nome(24f));
        centrar(g2, Marca.NOME, 188);
        g2.setColor(new Color(170, 180, 198));
        g2.setFont(Marca.subtitulo(13f));
        centrar(g2, Marca.SUBTITULO, 212);

        // barra de progresso
        int bx = 70, by = 236, bw = w - 140, bh = 8;
        g2.setColor(new Color(255, 255, 255, 28));
        g2.fill(new RoundRectangle2D.Float(bx, by, bw, bh, bh, bh));
        int cheio = Math.round(bw * progresso / 100f);
        if (cheio > 0) {
            g2.setPaint(new GradientPaint(bx, 0, new Color(255, 150, 30), bx + bw, 0, DOURADO));
            g2.fill(new RoundRectangle2D.Float(bx, by, Math.max(bh, cheio), bh, bh, bh));
        }

        // versão em baixo
        g2.setColor(new Color(130, 140, 160));
        g2.setFont(new Font(Plataforma.fonte("Segoe UI"), Font.PLAIN, 12));
        if (versao != null && !versao.isEmpty()) centrar(g2, versao, h - 22);

        // contorno fino
        g2.setColor(new Color(255, 196, 46, 90));
        g2.setStroke(new BasicStroke(1.5f));
        g2.draw(new RoundRectangle2D.Float(0.75f, 0.75f, w - 1.5f, h - 1.5f, 28, 28));
    }

    private static void centrar(Graphics2D g2, String s, int y) {
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(s, (LARGURA - fm.stringWidth(s)) / 2, y);
    }

    // lê o icon.png e corta a margem transparente à volta do desenho
    private static Image carregar(String nome) {
        try {
            java.awt.image.BufferedImage img = null;
            java.net.URL url = EcraCarregamento.class.getResource("/" + nome);
            if (url != null) img = javax.imageio.ImageIO.read(url);
            else if (Plataforma.recurso(nome).exists()) img = javax.imageio.ImageIO.read(Plataforma.recurso(nome));
            if (img == null) return null;
            int x0 = img.getWidth(), y0 = img.getHeight(), x1 = -1, y1 = -1;
            for (int y = 0; y < img.getHeight(); y += 2) {
                for (int x = 0; x < img.getWidth(); x += 2) {
                    if ((img.getRGB(x, y) >>> 24) > 16) {
                        x0 = Math.min(x0, x); y0 = Math.min(y0, y);
                        x1 = Math.max(x1, x); y1 = Math.max(y1, y);
                    }
                }
            }
            if (x1 < 0) return img;
            java.awt.image.BufferedImage cortada = img.getSubimage(x0, y0, x1 - x0 + 1, y1 - y0 + 1);
            // reduz já para um tamanho pequeno: fica mais nítido e desenha mais depressa
            double esc = Math.min(1.0, 260.0 / Math.max(cortada.getWidth(), cortada.getHeight()));
            int lw = (int) Math.round(cortada.getWidth() * esc), lh = (int) Math.round(cortada.getHeight() * esc);
            java.awt.image.BufferedImage pequena = new java.awt.image.BufferedImage(lw, lh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = pequena.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(cortada.getScaledInstance(lw, lh, Image.SCALE_SMOOTH), 0, 0, null);
            g.dispose();
            return pequena;
        } catch (Exception e) {
            return null;
        }
    }
}
