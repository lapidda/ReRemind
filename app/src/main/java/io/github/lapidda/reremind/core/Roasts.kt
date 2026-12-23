package io.github.lapidda.reremind.core

import kotlin.random.Random

/** The tone gets harsher with every day a TODO stays overdue. */
object Roasts {
    private const val TODO = "{todo}"
    private const val COUNT = "{n}"
    private const val REMEMBER = 8

    data class Roast(val text: String, val template: String)

    fun pick(overdue: List<Todo>, severity: Int, recent: List<String>, random: Random = Random): Roast {
        val tiers = if (overdue.size == 1) single else multiple
        val tier = tiers[severity.coerceIn(0, tiers.lastIndex)]
        val template = tier.filter { it !in recent }.ifEmpty { tier }.random(random)
        val text = template.replace(COUNT, overdue.size.toString()).replace(TODO, overdue.first().title)
        return Roast(text, template)
    }

    fun remember(recent: List<String>, roast: Roast) = (recent + roast.template).takeLast(REMEMBER)

    internal val single = listOf(
        // Day 0: teasing
        listOf(
            "Tick, tack. „$TODO“ wäre dann jetzt fällig gewesen.",
            "Die Deadline für „$TODO“ hast du selbst ausgesucht. Nur mal so.",
            "„$TODO“ hat auf dich gewartet. Du bist nicht gekommen. Autsch.",
            "Kleiner Hinweis: „$TODO“ erledigt sich nicht von allein. Ich hab's beobachtet.",
            "Deadline verpasst! Bestimmt nur, weil du so wahnsinnig beschäftigt warst. Oder?",
            "„$TODO“ ist überfällig. Noch bin ich nett.",
        ),
        // Day 1: sarcastic
        listOf(
            "„$TODO“ ist seit gestern überfällig. Lief wohl was Gutes auf Netflix.",
            "Neuer Tag, neue Chance, „$TODO“ wieder nicht zu machen.",
            "Gestern hast du bestimmt „morgen“ gesagt. Rate mal, was heute ist.",
            "Ich will ja nichts sagen, aber Faultiere machen dir gerade Komplimente.",
            "„$TODO“ lässt fragen, ob du noch lebst.",
            "Vom Wegwischen wird „$TODO“ auch nicht fertig, du Stratege.",
            "Prokrastinieren kannst du ja. Jetzt probier mal die andere Sache.",
        ),
        // Day 2: rude
        listOf(
            "Zwei Tage. Für „$TODO“. Andere Leute bauen in der Zeit ein Haus.",
            "Deine Ausreden sind inzwischen besser gepflegt als deine TODO-Liste.",
            "„$TODO“ setzt langsam Staub an. Genau wie deine Motivation.",
            "Dein Handy liegt in deiner Hand. Also nicht so tun, als wärst du beschäftigt.",
            "Wenn Aufschieben olympisch wäre, kämst du zu spät zur Siegerehrung.",
            "Ich bin ein Stück Software und hab heute trotzdem mehr geschafft als du.",
            "Steh auf. Mach „$TODO“. So schwer ist das nicht, du Couchkartoffel.",
            "„$TODO“ wartet immer noch. Es hat mehr Durchhaltevermögen als du.",
        ),
        // Day 3: mean
        listOf(
            "Drei Tage! „$TODO“ hat inzwischen mehr Charakter als du.",
            "Selbst eine Schnecke wäre längst durch. Rückwärts. Mit Gepäck.",
            "Du hast die Disziplin einer nassen Nudel.",
            "Dein innerer Schweinehund hat keinen Gegner, er hat einen Angestellten.",
            "Ich würde dich ja ein Vorbild nennen, aber höchstens als Warnhinweis.",
            "„$TODO“. Immer noch. Meine Fresse, das ist doch keine Raketenwissenschaft.",
            "Du behandelst deine Deadlines wie AGB: gesehen, ignoriert, weggeklickt.",
            "Du schiebst mehr vor dir her als ein Schneepflug im Januar.",
            "Glückwunsch, du hast heute schon wieder erfolgreich nichts geschafft.",
        ),
        // Day 4 and later: savage
        listOf(
            "Verdammte Scheiße, mach endlich „$TODO“!",
            "Wie kann man an „$TODO“ so spektakulär scheitern? Das ist fast schon Kunst.",
            "Dein Rückgrat hat angerufen. Es kommt nicht zurück.",
            "Du bist der Grund, warum es Deadlines gibt. Und warum sie nichts bringen.",
            "Ich nerve dich jetzt zehnmal am Tag. Und ich hab Akku. Beweg deinen Arsch.",
            "„$TODO“ wird noch auf deiner Liste stehen, wenn die Sonne verglüht.",
            "Beeindruckend. So viel Nichts in so kurzer Zeit schafft nicht jeder.",
            "Ein Stein hat mehr Antrieb. Und der Stein hat wenigstens keine TODO-App installiert.",
            "Du hast eine App installiert, die dich anschreit, und bist SELBST DAFÜR zu faul.",
            "Weißt du, was peinlicher ist als „$TODO“? Es nach all den Tagen immer noch nicht gemacht zu haben.",
            "Himmel, Arsch und Zwirn: „$TODO“! Jetzt! Nicht gleich. Jetzt!",
            "Selbst dein WLAN-Router macht öfter was Sinnvolles. Und der hängt nur rum.",
            "Kontinentalplatten sind schneller als du. Und die haben wenigstens eine Richtung.",
            "Noch so ein Tag und ich benenne „$TODO“ in „Lebenslüge“ um.",
        ),
    )

    internal val multiple = listOf(
        listOf(
            "$COUNT TODOs überfällig. Du sammelst die wohl.",
            "Gleich $COUNT Deadlines verpasst. Mengenrabatt gibt's hier keinen.",
            "$COUNT TODOs warten auf dich. Noch sind sie höflich.",
            "Eins vergessen kann passieren. Aber $COUNT?",
        ),
        listOf(
            "$COUNT TODOs überfällig. Ist das eine Liste oder ein Denkmal?",
            "Deine $COUNT überfälligen TODOs gründen gerade eine Selbsthilfegruppe.",
            "Such dir eins aus. Irgendeins. $COUNT stehen zur Wahl.",
            "$COUNT Mal „mach ich morgen“. Heute ist morgen.",
        ),
        listOf(
            "$COUNT offene TODOs, null Fortschritt. Mathe kann so traurig sein.",
            "Du hast $COUNT Aufgaben und die Energie einer leeren Batterie.",
            "$COUNT TODOs! Andere haben Hobbys, du hast Rückstände.",
            "Deine Liste wächst schneller als deine Ausreden. Und das will was heißen.",
            "Fang mit dem kleinsten an, du Couchkartoffel. Es sind ja nur $COUNT.",
        ),
        listOf(
            "$COUNT TODOs überfällig. Das ist keine Pechsträhne, das ist dein Lebensstil.",
            "Deine TODO-Liste ist ein Friedhof, und du gießt nicht mal die Blumen.",
            "$COUNT Stück. Meine Fresse. Schämt sich hier wenigstens einer von uns?",
            "Bei $COUNT überfälligen TODOs hilft kein Kalender mehr, da hilft nur Aufstehen.",
            "Du hast $COUNT Baustellen und nicht mal einen Helm auf.",
        ),
        listOf(
            "$COUNT TODOs! Beweg endlich deinen Arsch!",
            "$COUNT verdammte TODOs. Der Berliner Flughafen wurde schneller fertig.",
            "Das ist keine TODO-Liste mehr, das ist ein Geständnis in $COUNT Punkten.",
            "$COUNT Aufgaben, und du starrst aufs Handy. Scheiße, bist du gut im Nichtstun.",
            "Nicht mal EINS von $COUNT. Das muss man auch erst mal hinkriegen.",
            "Ich hab $COUNT Gründe, dich anzuschreien, und alle Zeit der Welt.",
            "Wenn du für $COUNT unerledigte TODOs Geld kriegen würdest, hättest du den Antrag nicht abgeschickt.",
            "Aufstehen. Machen. Abhaken. $COUNT Mal. Herrgott, das ist kein Hexenwerk!",
        ),
    )
}
