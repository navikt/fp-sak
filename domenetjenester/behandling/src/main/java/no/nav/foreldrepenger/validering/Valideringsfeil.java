package no.nav.foreldrepenger.validering;

import java.util.Collection;
import java.util.List;

import no.nav.vedtak.exception.ValideringException;

public class Valideringsfeil extends ValideringException {

    public Valideringsfeil(Collection<FeltFeilDto> feltFeil) {
        this(feltFeil.stream().map(f -> new no.nav.vedtak.feil.FeltFeilDto(f.getNavn(), f.getMelding())).toList());
    }

    private Valideringsfeil(List<no.nav.vedtak.feil.FeltFeilDto> feltFeil) {
        super(valideringsfeil(feltFeil), feltFeil);
    }

    public Valideringsfeil medAksjonspunktKode(String aksjonspunktKode) {
        return new Valideringsfeil(getFeltFeil().stream().map(f -> f.medKode(aksjonspunktKode)).toList());
    }

    private static String valideringsfeil(List<no.nav.vedtak.feil.FeltFeilDto> feltFeil) {
        var feltNavn = feltFeil.stream()
            .map(no.nav.vedtak.feil.FeltFeilDto::navn)
            .toList();
        var feltMelding = feltFeil.stream()
            .map(f -> f.navn() + " - " + f.melding())
            .toList();
        return String.format("Validering av felt %s. Vennligst kontroller feltverdier: %s", feltNavn, feltMelding);
    }

}
