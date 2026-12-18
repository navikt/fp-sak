package no.nav.foreldrepenger.behandlingslager.aktør;

import java.time.LocalDate;
import java.util.Objects;

import no.nav.foreldrepenger.behandlingslager.geografisk.Landkoder;
import no.nav.foreldrepenger.domene.typer.PersonIdent;

public record PersoninfoFalskIdentitet(PersonIdent personIdent,
                                       String navn,
                                       LocalDate fødselsdato,
                                       NavBrukerKjønn kjønn,
                                       Landkoder statsborgerskap,
                                       PersonstatusType personstatus) {
    public PersoninfoFalskIdentitet {
        // Kan mangle fødselsdato og personIdent
        Objects.requireNonNull(navn, "Falsk identitet skal ha navn");
        Objects.requireNonNull(kjønn, "Falsk identitet skal ha kjønn");
        Objects.requireNonNull(statsborgerskap, "Falsk identitet skal ha statsborgerskap");
        Objects.requireNonNull(personstatus, "Falsk identitet skal ha personstatus");
    }

}
