package no.nav.foreldrepenger.behandlingslager.behandling.opptjening;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class OpptjeningTest {

    private static final LocalDate TOM = LocalDate.now();
    private static final LocalDate FOM = TOM.minusMonths(10);

    @Test
    void har_ikke_aktivitet_som_kan_gi_opptjening_uten_aktiviteter() {
        var opptjening = new Opptjening(FOM, TOM);

        assertThat(opptjening.harAktivitetSomKanGiOpptjening()).isFalse();
    }

    @Test
    void har_ikke_aktivitet_som_kan_gi_opptjening_med_kun_utenlandsk_arbeidsforhold() {
        var opptjening = new Opptjening(FOM, TOM);
        opptjening.setOpptjeningAktivitet(List.of(aktivitet(OpptjeningAktivitetType.UTENLANDSK_ARBEIDSFORHOLD)));

        assertThat(opptjening.harAktivitetSomKanGiOpptjening()).isFalse();
    }

    @Test
    void har_aktivitet_som_kan_gi_opptjening_med_annen_aktivitet_enn_utenlandsk_arbeidsforhold() {
        var opptjening = new Opptjening(FOM, TOM);
        opptjening.setOpptjeningAktivitet(List.of(aktivitet(OpptjeningAktivitetType.UTENLANDSK_ARBEIDSFORHOLD),
            aktivitet(OpptjeningAktivitetType.ARBEID)));

        assertThat(opptjening.harAktivitetSomKanGiOpptjening()).isTrue();
    }

    private static OpptjeningAktivitet aktivitet(OpptjeningAktivitetType type) {
        return new OpptjeningAktivitet(FOM, TOM, type, OpptjeningAktivitetKlassifisering.BEKREFTET_GODKJENT);
    }
}
