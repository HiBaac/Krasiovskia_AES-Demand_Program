public class Reator {

    private int potenciaMWt;
    private int potenciaMWe;

    public Reator(int potenciaMWt, int potenciaMWe) {
        this.potenciaMWt = potenciaMWt;
        this.potenciaMWe = potenciaMWe;
    }

    public int getPotenciaMWt() {
        return potenciaMWt;
    }

    public int getPotenciaMWe() {
        return potenciaMWe;
    }

    // ajuste em MWe (pode ser negativo ou decimal). Depois do patch, cada MWe custa mais de 2 MWt
    // (cerca de 2,5 a 2,7 conforme a demanda), por isso usa-se a mesma curva da base de dados nova:
    // O ajuste é por turbina (cada turbina é D/2), por isso as duas juntas mudam 2 x ajuste:
    // MWt a mais = curva(demanda + 2 x ajuste) - curva(demanda)
    public void aplicarMargem(double margem) {
        double antes = ReatorService.curvaMWt(potenciaMWe);
        double depois = ReatorService.curvaMWt(potenciaMWe + 2 * margem);
        this.potenciaMWt += (int) Math.round(depois - antes);
    }
}