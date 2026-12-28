package app.vellum.reader.core.epub

import app.vellum.reader.core.common.IoDispatcher
import app.vellum.reader.core.model.DictionaryEntry
import app.vellum.reader.core.model.DictionarySource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline-first dictionary service backed by a curated built-in lexicon of literary and
 * academic English terms. Online lookup is strictly opt-in via user settings.
 */
@Singleton
class DictionaryService @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun lookup(rawWord: String, allowOnline: Boolean): DictionaryEntry = withContext(ioDispatcher) {
        val cleaned = rawWord.trim().trim { !it.isLetter() && it != '-' }.lowercase(Locale.ROOT)
        if (cleaned.isBlank()) {
            return@withContext DictionaryEntry(word = rawWord, source = DictionarySource.NOT_FOUND)
        }

        // 1. Offline exact or stemmed match
        lookupOffline(cleaned)?.let { return@withContext it }

        // 2. Optional online lookup ONLY when user explicitly opted in
        if (allowOnline) {
            lookupOnline(cleaned)?.let { return@withContext it }
        }

        DictionaryEntry(
            word = cleaned,
            source = DictionarySource.NOT_FOUND,
        )
    }

    private fun lookupOffline(word: String): DictionaryEntry? {
        lexicon[word]?.let { return it }
        val candidates = listOfNotNull(
            word.removeSuffix("s").takeIf { it.length > 2 && word.endsWith("s") },
            word.removeSuffix("es").takeIf { it.length > 2 && word.endsWith("es") },
            word.removeSuffix("ed").takeIf { it.length > 2 && word.endsWith("ed") },
            word.removeSuffix("d").takeIf { it.length > 2 && word.endsWith("d") },
            word.removeSuffix("ing").takeIf { it.length > 2 && word.endsWith("ing") },
            word.removeSuffix("ly").takeIf { it.length > 2 && word.endsWith("ly") },
            word.removeSuffix("ness").takeIf { it.length > 2 && word.endsWith("ness") },
            if (word.endsWith("ies") && word.length > 4) word.dropLast(3) + "y" else null,
        )
        return candidates.firstNotNullOfOrNull { lexicon[it] }
    }

    private fun lookupOnline(word: String): DictionaryEntry? = runCatching {
        val encoded = URLEncoder.encode(word, "UTF-8")
        val conn = (URL("https://api.dictionaryapi.dev/api/v2/entries/en/$encoded").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
        }
        try {
            if (conn.responseCode != 200) return@runCatching null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = json.parseToJsonElement(body).jsonArray.firstOrNull()?.jsonObject ?: return@runCatching null
            val phonetic = root["phonetic"]?.jsonPrimitive?.content
                ?: root["phonetics"]?.jsonArray?.firstOrNull {
                    it.jsonObject["text"]?.jsonPrimitive?.content?.isNotBlank() == true
                }?.jsonObject?.get("text")?.jsonPrimitive?.content
            val meaningObj = root["meanings"]?.jsonArray?.firstOrNull()?.jsonObject
            val pos = meaningObj?.get("partOfSpeech")?.jsonPrimitive?.content
            val defs = meaningObj?.get("definitions")?.jsonArray?.take(3)?.mapNotNull {
                it.jsonObject["definition"]?.jsonPrimitive?.content
            }.orEmpty()
            val example = meaningObj?.get("definitions")?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("example")?.jsonPrimitive?.content
            if (defs.isEmpty()) return@runCatching null
            DictionaryEntry(
                word = word,
                phonetic = phonetic,
                partOfSpeech = pos,
                definitions = defs,
                example = example,
                source = DictionarySource.ONLINE_LOOKUP,
            )
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun entry(word: String, phonetic: String, pos: String, def: String, ex: String? = null) =
        word to DictionaryEntry(word, phonetic, pos, listOf(def), ex, DictionarySource.OFFLINE_BUILT_IN)

    // Curated offline literary & everyday vocabulary lexicon
    private val lexicon: Map<String, DictionaryEntry> = mapOf(
        entry("alacrity", "/əˈlæk.rɪ.ti/", "noun", "Brisk and cheerful readiness.", "She accepted the invitation with alacrity."),
        entry("ameliorate", "/əˈmiː.li.ə.reɪt/", "verb", "To make something bad or unsatisfactory better."),
        entry("anachronism", "/əˈnæk.rə.nɪ.zəm/", "noun", "A thing belonging to a period other than the one depicted."),
        entry("aporia", "/əˈpɔː.ri.ə/", "noun", "An irresolvable internal contradiction or logical disjunction in a text."),
        entry("arcane", "/ɑːrˈkeɪn/", "adjective", "Understood by few; mysterious or secret."),
        entry("avarice", "/ˈæv.ər.ɪs/", "noun", "Extreme greed for wealth or material gain."),
        entry("benevolent", "/bəˈnev.ə.lənt/", "adjective", "Well-meaning and kindly disposed."),
        entry("bucolic", "/bjuːˈkɒl.ɪk/", "adjective", "Relating to the pleasant aspects of the countryside and country life."),
        entry("cacophony", "/kəˈkɒf.ə.ni/", "noun", "A harsh, discordant mixture of sounds."),
        entry("candor", "/ˈkæn.dər/", "noun", "The quality of being open and honest in expression; frankness."),
        entry("capricious", "/kəˈprɪʃ.əs/", "adjective", "Given to sudden and unaccountable changes of mood or behavior."),
        entry("chiaroscuro", "/kiˌɑː.rəˈskjʊə.rəʊ/", "noun", "The treatment of strong contrasts between light and dark."),
        entry("cogent", "/ˈkəʊ.dʒənt/", "adjective", "Clear, logical, and convincing."),
        entry("colophon", "/ˈkɒl.ə.fɒn/", "noun", "A publisher's emblem or note detailing a book's production and typography."),
        entry("concise", "/kənˈsaɪs/", "adjective", "Giving a lot of information clearly and in a few words."),
        entry("conflagration", "/ˌkɒn.fləˈɡreɪ.ʃən/", "noun", "An extensive fire that destroys a great deal of land or property."),
        entry("contemplation", "/ˌkɒn.temˈpleɪ.ʃən/", "noun", "Deep reflective thought."),
        entry("credulous", "/ˈkred.jʊ.ləs/", "adjective", "Having or showing too great a readiness to believe things."),
        entry("denouement", "/ˌdeɪ.nuːˈmɒ̃/", "noun", "The final resolution of a narrative's strands of plot."),
        entry("desultory", "/ˈdes.əl.tər.i/", "adjective", "Lacking a plan, purpose, or enthusiasm."),
        entry("diaphanous", "/daɪˈæf.ə.nəs/", "adjective", "Light, delicate, and translucent."),
        entry("diffident", "/ˈdɪf.ɪ.dənt/", "adjective", "Modest or shy because of a lack of self-confidence."),
        entry("ebullient", "/ɪˈbʌl.jənt/", "adjective", "Cheerful and full of energy."),
        entry("edify", "/ˈed.ɪ.faɪ/", "verb", "To instruct or improve someone morally or intellectually."),
        entry("effulgent", "/ɪˈfʌl.dʒənt/", "adjective", "Shining brightly; radiant."),
        entry("elegy", "/ˈel.ɪ.dʒi/", "noun", "A poem of serious reflection, typically a lament for the dead."),
        entry("eloquent", "/ˈel.ə.kwənt/", "adjective", "Fluent or persuasive in speaking or writing."),
        entry("ephemeral", "/ɪˈfem.ər.əl/", "adjective", "Lasting for a very short time."),
        entry("epigraph", "/ˈep.ɪ.ɡrɑːf/", "noun", "A short quotation at the beginning of a book or chapter suggesting its theme."),
        entry("epistolary", "/ɪˈpɪs.tə.lər.i/", "adjective", "Relating to the writing of letters or a novel told through correspondence."),
        entry("equanimity", "/ˌek.wəˈnɪm.ɪ.ti/", "noun", "Mental calmness, composure, and evenness of temper."),
        entry("erudite", "/ˈer.uː.daɪt/", "adjective", "Having or showing great knowledge or learning."),
        entry("esoteric", "/ˌes.əˈter.ɪk/", "adjective", "Intended for or likely to be understood by only a small number of people."),
        entry("evanescent", "/ˌev.əˈnes.ənt/", "adjective", "Soon passing out of sight, memory, or existence; quickly fading."),
        entry("exegesis", "/ˌek.sɪˈdʒiː.sɪs/", "noun", "Critical explanation or interpretation of a text."),
        entry("fastidious", "/fæˈstɪd.i.əs/", "adjective", "Very attentive to and concerned about accuracy and detail."),
        entry("fecund", "/ˈfiː.kənd/", "adjective", "Producing or capable of producing an abundance of offspring or new ideas."),
        entry("folio", "/ˈfəʊ.li.əʊ/", "noun", "A large sheet of paper folded once to make two leaves of a book."),
        entry("furtive", "/ˈfɜː.tɪv/", "adjective", "Attempting to avoid notice or attention, typically because of guilt."),
        entry("garrulous", "/ˈɡær.ə.ləs/", "adjective", "Excessively talkative, especially on trivial matters."),
        entry("halcyon", "/ˈhæl.si.ən/", "adjective", "Denoting a period of time in the past that was idyllically happy and peaceful."),
        entry("harbinger", "/ˈhɑː.bɪn.dʒər/", "noun", "A person or thing that announces or signals the approach of another."),
        entry("hermeneutics", "/ˌhɜː.məˈnjuː.tɪks/", "noun", "The branch of knowledge dealing with interpretation, especially of texts."),
        entry("iconoclast", "/aɪˈkɒn.ə.klæst/", "noun", "A person who challenges cherished beliefs or institutions."),
        entry("ignominious", "/ˌɪɡ.nəˈmɪn.i.əs/", "adjective", "Deserving or causing public disgrace or shame."),
        entry("imminent", "/ˈɪm.ɪ.nənt/", "adjective", "About to happen."),
        entry("impetuous", "/ɪmˈpetʃ.u.əs/", "adjective", "Acting or done quickly and without thought or care."),
        entry("incandescent", "/ˌɪn.kænˈdes.ənt/", "adjective", "Emitting light as a result of being heated; brilliant."),
        entry("indolent", "/ˈɪn.də.lənt/", "adjective", "Wanting to avoid activity or exertion; lazy."),
        entry("ineffable", "/ɪnˈef.ə.bəl/", "adjective", "Too great or extreme to be expressed or described in words."),
        entry("inexorable", "/ɪnˈek.sər.ə.bəl/", "adjective", "Impossible to stop or prevent."),
        entry("insouciant", "/ɪnˈsuː.si.ənt/", "adjective", "Showing a casual lack of concern; indifferent."),
        entry("intransigent", "/ɪnˈtræn.sɪ.dʒənt/", "adjective", "Unwilling or refusing to change one's views."),
        entry("laconic", "/ləˈkɒn.ɪk/", "adjective", "Using very few words."),
        entry("languid", "/ˈlæŋ.ɡwɪd/", "adjective", "Displaying or having a disinclination for physical exertion; slow and relaxed."),
        entry("liminal", "/ˈlɪm.ɪ.nəl/", "adjective", "Occupying a position at, or on both sides of, a boundary or threshold."),
        entry("loath", "/ləʊθ/", "adjective", "Reluctant; unwilling."),
        entry("lucid", "/ˈluː.sɪd/", "adjective", "Expressed clearly; easy to understand."),
        entry("luminous", "/ˈluː.mɪ.nəs/", "adjective", "Full of or shedding light; bright or shining."),
        entry("magnanimous", "/mæɡˈnæn.ɪ.məs/", "adjective", "Generous or forgiving, especially toward a rival or less powerful person."),
        entry("melancholy", "/ˈmel.ən.kɒl.i/", "noun", "A feeling of pensive sadness, typically with no obvious cause."),
        entry("mellifluous", "/meˈlɪf.lu.əs/", "adjective", "Sweet or musical; pleasant to hear."),
        entry("monograph", "/ˈmɒn.ə.ɡrɑːf/", "noun", "A detailed written study of a single specialized subject."),
        entry("mutable", "/ˈmjuː.tə.bəl/", "adjective", "Liable to change."),
        entry("nebulous", "/ˈneb.jʊ.ləs/", "adjective", "In the form of a cloud or haze; vague or ill-defined."),
        entry("nostalgia", "/nɒˈstæl.dʒə/", "noun", "A sentimental longing or wistful affection for the past."),
        entry("obfuscate", "/ˈɒb.fʌs.keɪt/", "verb", "To render obscure, unclear, or unintelligible."),
        entry("oblique", "/əˈbliːk/", "adjective", "Not explicit or done in a direct way; slanting."),
        entry("onerous", "/ˈəʊ.nər.əs/", "adjective", "Involving an amount of effort and difficulty that is oppressively burdensome."),
        entry("opaque", "/əʊˈpeɪk/", "adjective", "Not able to be seen through; hard to understand."),
        entry("palimpsest", "/ˈpæl.ɪmp.sest/", "noun", "A manuscript on which later writing has been superimposed on effaced earlier writing."),
        entry("parable", "/ˈpær.ə.bəl/", "noun", "A simple story used to illustrate a moral or spiritual lesson."),
        entry("parchment", "/ˈpɑːtʃ.mənt/", "noun", "A stiff, flat, thin material made from prepared animal skin used as a writing surface."),
        entry("pensive", "/ˈpen.sɪv/", "adjective", "Engaged in, involving, or reflecting deep or serious thought."),
        entry("perfunctory", "/pəˈfʌŋk.tər.i/", "adjective", "Carried out with a minimum of effort or reflection."),
        entry("perspicacious", "/ˌpɜː.spɪˈkeɪ.ʃəs/", "adjective", "Having a ready insight into and understanding of things."),
        entry("petrichor", "/ˈpet.rɪ.kɔːr/", "noun", "A pleasant smell that frequently accompanies the first rain after dry weather."),
        entry("phlegmatic", "/fleɡˈmæt.ɪk/", "adjective", "Having an unemotional and stolidly calm disposition."),
        entry("plangent", "/ˈplæn.dʒənt/", "adjective", "Loud, reverberating, and often melancholy in sound."),
        entry("précis", "/ˈpreɪ.siː/", "noun", "A summary or abstract of a text or speech."),
        entry("prescient", "/ˈpres.i.ənt/", "adjective", "Having or showing knowledge of events before they take place."),
        entry("prosaic", "/prəʊˈzeɪ.ɪk/", "adjective", "Having the style or diction of prose; commonplace or unromantic."),
        entry("quixotic", "/kwɪkˈsɒt.ɪk/", "adjective", "Exceedingly idealistic; unrealistic and impractical."),
        entry("recalcitrant", "/rɪˈkæl.sɪ.trənt/", "adjective", "Having an obstinately uncooperative attitude toward authority."),
        entry("recondite", "/ˈrek.ən.daɪt/", "adjective", "Little known; abstruse."),
        entry("redolent", "/ˈred.ə.lənt/", "adjective", "Strongly reminiscent or suggestive of something; fragrant."),
        entry("reticent", "/ˈret.ɪ.sənt/", "adjective", "Not revealing one's thoughts or feelings readily."),
        entry("reverie", "/ˈrev.ər.i/", "noun", "A state of being pleasantly lost in one's thoughts; a daydream."),
        entry("sagacious", "/səˈɡeɪ.ʃəs/", "adjective", "Having or showing keen mental discernment and good judgment."),
        entry("salient", "/ˈseɪ.li.ənt/", "adjective", "Most noticeable or important."),
        entry("sanguine", "/ˈsæŋ.ɡwɪn/", "adjective", "Optimistic or positive, especially in an apparently bad situation."),
        entry("sardonic", "/sɑːˈdɒn.ɪk/", "adjective", "Grimly mocking or cynical."),
        entry("sere", "/sɪər/", "adjective", "Dry or withered."),
        entry("serendipity", "/ˌser.ənˈdɪp.ɪ.ti/", "noun", "The occurrence of events by chance in a happy or beneficial way."),
        entry("soliloquy", "/səˈlɪl.ə.kwi/", "noun", "An act of speaking one's thoughts aloud regardless of hearers."),
        entry("solitude", "/ˈsɒl.ɪ.tjuːd/", "noun", "The state or situation of being alone, often peacefully."),
        entry("somnambulist", "/sɒmˈnæm.bjʊ.lɪst/", "noun", "A sleepwalker."),
        entry("soporific", "/ˌsɒp.əˈrɪf.ɪk/", "adjective", "Tending to induce drowsiness or sleep."),
        entry("stolid", "/ˈstɒl.ɪd/", "adjective", "Calm, dependable, and showing little emotion."),
        entry("sublime", "/səˈblaɪm/", "adjective", "Of such excellence, grandeur, or beauty as to inspire great admiration or awe."),
        entry("supercilious", "/ˌsuː.pəˈsɪl.i.əs/", "adjective", "Behaving or looking as though one thinks one is superior to others."),
        entry("surreptitious", "/ˌsʌr.əpˈtɪʃ.əs/", "adjective", "Kept secret, especially because it would not be approved of."),
        entry("taciturn", "/ˈtæs.ɪ.tɜːn/", "adjective", "Reserved or uncommunicative in speech; saying little."),
        entry("talisman", "/ˈtæl.ɪz.mən/", "noun", "An object thought to have magic powers and bring good luck."),
        entry("tenuous", "/ˈten.ju.əs/", "adjective", "Very weak or slight."),
        entry("trenchant", "/ˈtren.tʃənt/", "adjective", "Vigorous or incisive in expression or style."),
        entry("ubiquitous", "/juːˈbɪk.wɪ.təs/", "adjective", "Present, appearing, or found everywhere."),
        entry("umbrage", "/ˈʌm.brɪdʒ/", "noun", "Offense or annoyance."),
        entry("vellum", "/ˈvel.əm/", "noun", "Fine parchment made originally from calfskin, prized for enduring manuscripts."),
        entry("verisimilitude", "/ˌver.ɪ.sɪˈmɪl.ɪ.tjuːd/", "noun", "The appearance of being true or real."),
        entry("verdant", "/ˈvɜː.dənt/", "adjective", "Green with grass or other rich vegetation."),
        entry("vernacular", "/vəˈnæk.jʊ.lər/", "noun", "The language or dialect spoken by ordinary people in a particular region."),
        entry("vicissitude", "/vɪˈsɪs.ɪ.tjuːd/", "noun", "A change of circumstances or fortune, typically one that is unwelcome."),
        entry("voracious", "/vəˈreɪ.ʃəs/", "adjective", "Wanting or devouring great quantities; eager in a pursuit such as reading."),
        entry("wanderlust", "/ˈwɒn.də.lʌst/", "noun", "A strong desire to travel."),
        entry("wistful", "/ˈwɪst.fəl/", "adjective", "Having or showing a feeling of vague or regretful longing."),
        entry("zephyr", "/ˈzef.ər/", "noun", "A soft, gentle breeze."),
    )
}
