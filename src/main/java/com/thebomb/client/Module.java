package com.thebomb.client;

public enum Module {
    MACE("AutoMace", true, "Min fall x0.1", 15),
    TRIGGER("TriggerBot", true, "Attack delay ms", 100),
    AIM("Aim Assist", true, "Range blocks", 16),
    CRYSTAL("AutoCrystal", true, "Placement delay ms", 600),
    ANCHOR("AutoAnchor", true, "Action delay ms", 800),
    CART("AutoTNT Minecart", true, "Sequence delay ms", 1000),
    XBOW("AutoXbow", true, "Action delay ms", 1400),
    COBWEB("CobwebPlace", false, "Cooldown ms", 250),
    PEARL("AutoPearlCatch", false, "Charge delay ms", 250),
    FLIGHT("Flight Assist", false, null, 0),
    ESP("Player ESP", false, null, 0),
    KEYS("Keystrokes HUD", false, null, 0),
    CPS("CPS Counter", false, null, 0),
    ARMOR("Armor HUD", false, null, 0);

    public final String title;
    public final boolean combat;
    public final String valueName;
    public final int defaultValue;
    public boolean enabled;
    public boolean keyActive;
    public int key = -1;
    public int value;
    public final Settings settings = new Settings();

    public static final class Settings {
        public int delayMs = 250;
        public int breakDelayMs = 250;
        public int placeDelayMs = 250;
        public int pearlDelayTicks = 2;
        public double range = 4.5;
        public double fov = 35.0;
        public double strength = 0.18;
        public double smoothing = 0.18;
        public double breachHeight = 1.5;
        public double densityHeight = 2.5;
        public double flightSpeed = 0.6;
        public boolean targetPlayers = true;
        public boolean targetMobs;
        public boolean safeAnchor = true;
        public boolean stopOnKill;
        public boolean autoObsidian;
        public boolean skipRail;
        public boolean skipPower;
        public boolean skipMinecart;
        public boolean skipCharge;
        public boolean skipFire;
        public boolean rightClick = true;
        public TargetMode targetMode = TargetMode.PLAYERS;
        public ObsidianItem obsidianItem = ObsidianItem.OBSIDIAN;
    }

    public enum TargetMode {
        PLAYERS, MOBS, BOTH;
        public TargetMode next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public enum ObsidianItem {
        OBSIDIAN, CRYING_OBSIDIAN;
        public ObsidianItem next() { return values()[(ordinal() + 1) % values().length]; }
        public net.minecraft.item.Item item() {
            return this == CRYING_OBSIDIAN ? net.minecraft.item.Items.CRYING_OBSIDIAN : net.minecraft.item.Items.OBSIDIAN;
        }
    }

    Module(String title, boolean combat, String valueName, int defaultValue) {
        this.title = title;
        this.combat = combat;
        this.valueName = valueName;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
        settings.delayMs = defaultValue;
        settings.placeDelayMs = defaultValue;
        settings.breakDelayMs = defaultValue;
        settings.range = "Range blocks".equals(valueName) ? defaultValue : 4.5;
    }

    public boolean isAction() { return this == COBWEB || this == PEARL || this == CART || this == XBOW; }
    public int step() { return this == AIM || this == MACE ? 1 : 50; }
}
