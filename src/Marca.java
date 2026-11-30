import java.awt.*;
import java.awt.font.TextAttribute;
import java.io.File;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import javax.swing.*;

// ===================== MARCA "Unifild" =====================
// O nome da marca escreve-se sempre com a letra do logo (Boldonse) e o subtítulo
// "Krasylovskya AES-Interactive Manual" em Open Sans sublinhado — igual ao logo e ao site.
// As duas letras são Google Fonts com licença SIL Open Font License (podem ir dentro da app).
//
// Onde pôr os ficheiros .ttf (a app procura por esta ordem):
//   1) dentro do .jar, na pasta fonts/   (põe-nos em src/fonts/ e entram no .jar ao exportar)
//   2) na pasta fonts/ ao lado da app    (ex.: C:\Program Files\Unifild\...\fonts\)
//   3) instaladas no Windows/Mac
// Se não houver nenhuma, usa uma letra parecida do sistema e a app funciona na mesma.
public final class Marca {

    public static final String NOME = "Unifild";
    public static final String SUBTITULO = "Krasylovskya AES-Interactive Manual";

    private static Font boldonse, openSans;
    private static boolean carregado;

    private Marca() { }

    private static synchronized void carregar() {
        if (carregado) return;
        carregado = true;
        boldonse = ler("Boldonse-Regular.ttf", "Boldonse");
        openSans = ler("OpenSans-Regular.ttf", "Open Sans");
        if (openSans == null) openSans = ler("OpenSans-VariableFont_wdth,wght.ttf", "Open Sans");
    }

    private static Font ler(String ficheiro, String familia) {
        // 1) dentro do .jar
        try (InputStream in = Marca.class.getResourceAsStream("/fonts/" + ficheiro)) {
            if (in != null) return registar(Font.createFont(Font.TRUETYPE_FONT, in));
        } catch (Exception e) {
            System.out.println("Letra " + ficheiro + " (jar): " + e.getMessage());
        }
        // 2) pasta fonts ao lado da app (no Mac, dentro da .app, em Contents/app/fonts)
        for (File pasta : new File[]{Plataforma.recurso("fonts"), pastaDaApp()}) {
            if (pasta == null) continue;
            File f = new File(pasta, ficheiro);
            if (!f.isFile()) continue;
            try {
                return registar(Font.createFont(Font.TRUETYPE_FONT, f));
            } catch (Exception e) {
                System.out.println("Letra " + f + ": " + e.getMessage());
            }
        }
        // 3) instalada no sistema
        for (String nome : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()) {
            if (nome.equalsIgnoreCase(familia)) return new Font(nome, Font.PLAIN, 12);
        }
        return null;
    }

    // a pasta "fonts" junto do .jar que está a correr (serve para a app instalada e para o .app do Mac)
    private static File pastaDaApp() {
        try {
            File jar = new File(Marca.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return new File(jar.isFile() ? jar.getParentFile() : jar, "fonts");
        } catch (Exception e) {
            return null;
        }
    }

    private static Font registar(Font f) {
        GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(f);   // para o HTML dos JLabel a encontrar
        return f;
    }

    // ---------- letras ----------
    // letra do nome "Unifild"
    public static Font nome(float tamanho) {
        carregar();
        if (boldonse != null) return boldonse.deriveFont(Font.PLAIN, tamanho);
        return new Font(existe("Arial Black") ? "Arial Black" : Font.SANS_SERIF, Font.BOLD, Math.round(tamanho));
    }

    // letra do subtítulo (sublinhado, como no logo)
    public static Font subtitulo(float tamanho) {
        carregar();
        Font base = openSans != null ? openSans.deriveFont(Font.PLAIN, tamanho)
                : new Font(existe("Segoe UI") ? "Segoe UI" : Font.SANS_SERIF, Font.PLAIN, Math.round(tamanho));
        Map<TextAttribute, Object> a = new HashMap<>();
        a.put(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON);
        return base.deriveFont(a);
    }

    private static boolean existe(String familia) {
        for (String n : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames())
            if (n.equalsIgnoreCase(familia)) return true;
        return false;
    }

    private static String familiaNome() {
        carregar();
        return boldonse != null ? boldonse.getFamily() : (existe("Arial Black") ? "Arial Black" : "SansSerif");
    }

    // ---------- "Unifild" no meio do texto ----------
    // Percorre a janela e, em cada etiqueta/botão onde apareça "Unifild", põe só essa palavra na letra da marca
    // (a cor e o resto do texto ficam como estavam). Chamar depois de mudar os textos (idioma, janelas novas).
    public static void aplicar(Component c) {
        if (c instanceof JLabel l) l.setText(marcar(l.getText()));
        else if (c instanceof AbstractButton b && !(c instanceof JMenu)) b.setText(marcar(b.getText()));
        if (c instanceof JMenu m) {
            for (int i = 0; i < m.getItemCount(); i++) if (m.getItem(i) != null) aplicar(m.getItem(i));
        }
        if (c instanceof Container ct) for (Component f : ct.getComponents()) aplicar(f);
    }

    private static final String MARCA_HTML = "<!--marca-->";

    static String marcar(String t) {
        if (t == null || !t.contains(NOME) || t.contains(MARCA_HTML)) return t;
        String span = "<span style=\"font-family:'" + familiaNome() + "'\">" + NOME + "</span>";
        if (t.regionMatches(true, 0, "<html>", 0, 6)) {
            // já é HTML: troca só a palavra fora das etiquetas <...>
            StringBuilder r = new StringBuilder(MARCA_HTML.length() + t.length() + 64);
            boolean dentro = false;
            for (int i = 0; i < t.length(); ) {
                char ch = t.charAt(i);
                if (ch == '<') dentro = true;
                if (!dentro && t.startsWith(NOME, i)) { r.append(span); i += NOME.length(); continue; }
                if (ch == '>') dentro = false;
                r.append(ch);
                i++;
            }
            return r.insert(6, MARCA_HTML).toString();
        }
        String esc = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
        return "<html>" + MARCA_HTML + esc.replace(NOME, span) + "</html>";
    }
}
