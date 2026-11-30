public enum Idioma {
    PT,        // Português
    EN,        // Inglês
    ES,        // Espanhol
    PL,        // Polaco
    CS,        // Checo
    DE,        // Alemão
    RU,        // Russo
    LV,        // Letão
    HR,        // Croata
    BS,        // Bósnio
    RO,        // Romeno
    SK,        // Eslovaco
    SL,        // Esloveno
    TR,        // Turco
    FR,        // Francês
    IT;        // Italiano

    public String getNome() {
        return switch (this) {
            case PT -> "Português";
            case EN -> "English";
            case ES -> "Español";
            case PL -> "Polski";
            case CS -> "Čeština";
            case DE -> "Deutsch";
            case RU -> "Русский";
            case LV -> "Latviešu";
            case HR -> "Hrvatski";
            case BS -> "Bosanski";
            case RO -> "Română";
            case SK -> "Slovenský";
            case SL -> "Slovenščina";
            case TR -> "Türkçe";
            case FR -> "Français";
            case IT -> "Italiano";
        };
    }

    public static Idioma fromNome(String nome) {
        return switch (nome) {
            case "Português" -> PT;
            case "English" -> EN;
            case "Español" -> ES;
            case "Polski" -> PL;
            case "Čeština" -> CS;
            case "Deutsch" -> DE;
            case "Русский" -> RU;
            case "Latviešu" -> LV;
            case "Hrvatski" -> HR;
            case "Bosanski" -> BS;
            case "Română" -> RO;
            case "Slovenský" -> SK;
            case "Slovenščina" -> SL;
            case "Türkçe" -> TR;
            case "Français" -> FR;
            case "Italiano" -> IT;
            default -> PT;
        };
    }
}
