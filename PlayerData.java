package com.darger;

import java.util.HashSet;
import java.util.Set;

public class PlayerData {
    public boolean awake;
    public int selected;
    public float[] progress = new float[Ability.values().length];
    public Set<String> wolves = new HashSet<>();

    public boolean unlocked(Ability a) {
        return awake && progress[a.ordinal()] >= a.goal;
    }
}
