package no.nav.foreldrepenger.domene.aksjonspunkt;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import no.nav.foreldrepenger.behandlingslager.virksomhet.Arbeidsgiver;
import no.nav.foreldrepenger.domene.modell.kodeverk.RefusjonUtfallÅrsak;
import no.nav.foreldrepenger.domene.typer.InternArbeidsforholdRef;

public record OverstyrtRefusjonEndring(List<RefusjonOverstyrtAndelEndring> refusjonOverstyrtAndelEndringer) {
    public record RefusjonOverstyrtAndelEndring(Arbeidsgiver arbeidsgiver, InternArbeidsforholdRef arbeidsforholdRef,
                                                List<RefusjonOverstyrtPeriode> refusjonsperioder) {}
    public record RefusjonOverstyrtPeriode(LocalDate fom, LocalDate tom, BigDecimal refusjonPrMnd, RefusjonUtfallÅrsak utfallÅrsak) {}
}
