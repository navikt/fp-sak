package no.nav.foreldrepenger.domene.modell.kodeverk;

public enum RefusjonUtfallÅrsak {
    IKKE_INNENFOR_FRIST("Ikke innenfor fristen"),
    UTMELDT("Utmeldt"),
    ALLEREDE_DIREKTE_UTBETALT("Allerede utbetalt direkte"),
    AVTALT_MED_ARBEIDSGIVER("Avtalt med arbeidsgiver");

    private final String navn;

    RefusjonUtfallÅrsak(String navn) {
        this.navn = navn;
    }

    public String getNavn() {
        return navn;
    }
}
