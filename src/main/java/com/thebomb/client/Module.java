package com.thebomb.client;

public enum Module {
    MACE("AutoMace (trainer)", true, "Min fall x0.1", 15),
    TRIGGER("TriggerBot (reaction)", true, "Cue delay ms", 100),
    AIM("Aim Assist (trainer)", true, "Range blocks", 16),
    CRYSTAL("AutoCrystal (drill)", true, "Goal ms", 600),
    ANCHOR("AutoAnchor (drill)", true, "Goal ms", 800),
    CART("TNT Minecart (drill)", true, "Goal ms", 1000),
    XBOW("AutoXbow (reload)", true, "Goal ms", 1400),
    COBWEB("CobwebPlace (SP)", false, "Cooldown ms", 250),
    PEARL("AutoPearlCatch (SP)", false, "Charge delay ms", 250),
    FLIGHT("Creative Flight", false, null, 0),
    KEYS("Keystrokes HUD", false, null, 0),
    CPS("CPS Counter", false, null, 0),
    ARMOR("Armor HUD", false, null, 0);

    public final String title;
    public final boolean combat;
    public final String valueName;
    public final int defaultValue;
    public boolean enabled;
    public int key = -1;
    public int value;

    Module(String title, boolean combat, String valueName, int defaultValue) {
        this.title = title;
        this.combat = combat;
        this.valueName = valueName;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public boolean isAction() { return this == COBWEB || this == PEARL; }
    public int step() { return this == AIM || this == MACE ? 1 : 50; }
}
