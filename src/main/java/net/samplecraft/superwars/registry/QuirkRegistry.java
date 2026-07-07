package net.samplecraft.superwars.registry;

import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.impl.*;

import java.util.*;

/**
 * Central registry for all 51 Quirks.
 * Each Quirk is registered with its string ID.
 * Random assignment picks from this pool.
 */
public class QuirkRegistry {

    private static final Map<String, Quirk> REGISTRY = new LinkedHashMap<>();
    private static final List<String> ID_POOL = new ArrayList<>();
    private static final Random RANDOM = new Random();

    public static void register() {
        // ---- Class 1-A (20) ----
        reg(new OneForAllQuirk());
        reg(new ExplosionQuirk());
        reg(new HalfColdHalfHotQuirk());
        reg(new ZeroGravityQuirk());
        reg(new EngineQuirk());
        reg(new FrogQuirk());
        reg(new CreationQuirk());
        reg(new DarkShadowQuirk());
        reg(new HardeningQuirk());
        reg(new AcidQuirk());
        reg(new EarphoneJackQuirk());
        reg(new ElectrificationQuirk());
        reg(new NavalLaserQuirk());
        reg(new InvisibilityQuirk());
        reg(new DupliArmsQuirk());
        reg(new TailQuirk());
        reg(new AnivoiceQuirk());
        reg(new SugarRushQuirk());
        reg(new TapeQuirk());
        reg(new PopOffQuirk());

        // ---- Class 1-B (19) ----
        reg(new SteelQuirk());
        reg(new CopyQuirk());
        reg(new BigFistQuirk());
        reg(new VinesQuirk());
        reg(new SofteningQuirk());
        reg(new BlackQuirk());
        reg(new SizeQuirk());
        reg(new PoltergeistQuirk());
        reg(new LizardTailSplitterQuirk());
        reg(new HornCannonQuirk());
        reg(new CemedineQuirk());
        reg(new GyrateQuirk());
        reg(new RazorSharpQuirk());
        reg(new WeldQuirk());
        reg(new MushroomQuirk());
        reg(new ComicQuirk());
        reg(new ScalesQuirk());
        reg(new TwinImpactQuirk());
        reg(new BeastQuirk());

        // ---- Class 1-C (1) ----
        reg(new BrainwashingQuirk());

        // ---- USJ Teachers (12) ----
        reg(new ErasureQuirk());
        reg(new AllMightOneForAllQuirk());
        reg(new BlackHoleQuirk());
        reg(new BloodControlQuirk());
        reg(new HighIntelligenceQuirk());
        reg(new CementQuirk());
        reg(new ClonesQuirk());
        reg(new HomingQuirk());
        reg(new HoundDogQuirk());
        reg(new SomnamblistQuirk());
        reg(new ExcavationQuirk());
        reg(new VoiceQuirk());

        SuperwarsMain.LOGGER.info("Registered {} Quirks.", REGISTRY.size());
    }

    private static void reg(Quirk q) {
        REGISTRY.put(q.getId(), q);
        ID_POOL.add(q.getId());
    }

    public static Quirk get(String id) {
        return REGISTRY.get(id);
    }

    public static String getRandomId() {
        return ID_POOL.get(RANDOM.nextInt(ID_POOL.size()));
    }

    public static Collection<Quirk> getAll() {
        return Collections.unmodifiableCollection(REGISTRY.values());
    }

    public static List<String> getAllIds() {
        return Collections.unmodifiableList(ID_POOL);
    }

    public static int getCount() {
        return REGISTRY.size();
    }

    public static boolean exists(String id) {
        return REGISTRY.containsKey(id);
    }
}
