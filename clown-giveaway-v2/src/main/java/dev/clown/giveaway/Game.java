package dev.clown.giveaway;

import java.util.*;

/** Arena is 1000 x 500 units; the screen scales it. */
class Game {
    static final String[] MODES = {
        "lava", "border", "flood", "cavein", "crusher_left", "crusher_right", "pincer", "tunnel", "spotlight", "ring",
        "backrooms", "zombies", "warden", "creepers", "ghosts", "infection",
        "meteors", "tnt", "anvils", "lightning", "lasers_across", "lasers_down", "crosshair", "mines",
        "draw", "duels", "colors", "hotpotato", "quadrants", "sudden"};
    static class Dot { String name; double x, y, dx, dy; boolean alive = true; int color; }
    static class Hazard {
        double x, y, w, h; int timer;
        Hazard(double x, double y, double w, double h, int timer) {
            this.x = x; this.y = y; this.w = w; this.h = h; this.timer = timer;
        }
        boolean hits(Dot d) { return Math.abs(d.x - x) < w && Math.abs(d.y - y) < h; }
    }
    final Random random = new Random();
    final List<Dot> players = new ArrayList<>(), monsters = new ArrayList<>();
    final List<Hazard> hazards = new ArrayList<>();
    private final Set<String> seen = new HashSet<>();
    String mode = "backrooms";
    boolean entries, running;
    Dot winner, pick;
    int ticks, safeColor, left;

    int index() { return Arrays.asList(MODES).indexOf(mode); }
    boolean zone() { return index() < 10; }

    void open(String m) { reset(); mode = Arrays.asList(MODES).contains(m) ? m : "backrooms"; entries = true; }

    void reset() {
        players.clear(); monsters.clear(); hazards.clear(); seen.clear();
        entries = running = false; winner = pick = null; ticks = 0;
    }

    void join(String account, String name) {
        if (!entries || players.size() >= Mod.config.maxPlayers || seen.contains(account)) return;
        if (players.stream().anyMatch(p -> p.name.equalsIgnoreCase(name))) return;
        seen.add(account);
        Dot d = spawn();
        d.name = name;
        d.color = 0xFF000000 | (name.hashCode() * 0x9E3779 & 0xFFFFFF) | 0x404040;
        players.add(d);
    }

    private Dot spawn() {
        Dot d = new Dot();
        d.x = 20 + random.nextInt(960); d.y = 30 + random.nextInt(450);
        return d;
    }

    boolean start() {
        if (!entries || players.size() < 2) return false;
        entries = false; running = true;
        int n = players.size();
        int count = switch (mode) {
            case "backrooms" -> n / 9; case "zombies" -> n / 4; case "creepers" -> n / 12;
            case "ghosts" -> n / 10; case "warden", "infection" -> 1; default -> 0;
        };
        if (index() >= 10 && index() < 16)
            for (int i = 0; i < Math.max(1, count); i++) monsters.add(spawn());
        return true;
    }

    List<Dot> alive() { return players.stream().filter(p -> p.alive).toList(); }

    boolean outside(double x, double y) {
        double s = Math.max(0, 1 - ticks / 900.0), d = Math.hypot(x - 500, (y - 250) * 2);
        return switch (mode) {
            case "lava" -> Math.abs(x - 500) > 500 * s || Math.abs(y - 250) > 250 * s;
            case "border" -> d > 720 * s;
            case "flood" -> y > 500 * s;
            case "cavein" -> y < 500 * (1 - s);
            case "crusher_left" -> x < 1000 * (1 - s);
            case "crusher_right" -> x > 1000 * s;
            case "pincer" -> Math.abs(x - 500) > 500 * s;
            case "tunnel" -> Math.abs(y - 250) > 250 * s;
            case "spotlight" -> Math.hypot(x - 500 - 300 * Math.sin(ticks / 80.0), y - 250) > 60 + 600 * s;
            case "ring" -> d < 350 * (1 - s) || d > 350 + 370 * s;
            default -> false;
        };
    }

    private void kill(Dot d) { if (d.alive && left > 1) { d.alive = false; left--; } }

    void tick() {
        for (Dot p : players) if (p.alive && p != winner) wander(p);
        if (!running) return;
        ticks++;
        List<Dot> alive = new ArrayList<>(alive());
        Collections.shuffle(alive, random);
        left = alive.size();
        Dot any = alive.get(0);
        if (zone()) { for (Dot p : alive) if (outside(p.x, p.y)) kill(p); }
        else if (!monsters.isEmpty()) chase(alive);
        else luckAndHazards(alive, any);
        if (ticks > 2400 && ticks % 10 == 0) kill(any); // every mode ends
        if (left == 1) { winner = alive().get(0); running = false; hazards.clear(); }
    }

    private void chase(List<Dot> alive) {
        if (ticks <= 40) return;
        double speed = switch (mode) { case "zombies" -> 0.9; case "warden" -> 4; case "infection" -> 2; default -> 1.5; }
            + ticks / 400.0;
        for (Dot m : List.copyOf(monsters)) {
            Dot target = null; double best = 1e9;
            for (Dot p : alive) {
                double dist = Math.hypot(p.x - m.x, p.y - m.y);
                if (p.alive && dist < best) { best = dist; target = p; }
            }
            if (target == null) return;
            if (mode.equals("ghosts") && random.nextInt(60) == 0) { m.x = target.x + 40; m.y = target.y; }
            if (best > speed) { m.x += (target.x - m.x) / best * speed; m.y += (target.y - m.y) / best * speed; }
            if (best >= 8 || random.nextInt(8) != 0) continue;
            if (mode.equals("creepers")) {
                for (Dot p : alive) if (Math.hypot(p.x - m.x, p.y - m.y) < 45) kill(p);
                Dot next = spawn(); m.x = next.x; m.y = next.y;
            } else {
                kill(target);
                if (mode.equals("infection") && !target.alive && monsters.size() < 60) {
                    Dot z = spawn(); z.x = target.x; z.y = target.y; monsters.add(z);
                }
            }
        }
    }

    private void luckAndHazards(List<Dot> alive, Dot any) {
        double grow = 1 + ticks / 1200.0;
        switch (mode) {
            case "meteors" -> drop(25, random.nextInt(1000), random.nextInt(500), 80 * grow, 60 * grow);
            case "tnt" -> drop(8, random.nextInt(1000), random.nextInt(500), 45 * grow, 35 * grow);
            case "anvils" -> drop(5, any.x, any.y, 18 * grow, 18 * grow);
            case "lightning" -> drop(12, any.x, any.y, 25 * grow, 40 * grow);
            case "lasers_across" -> drop(30, 500, random.nextInt(500), 500, 20 * grow);
            case "lasers_down" -> drop(30, random.nextInt(1000), 250, 25 * grow, 250);
            case "crosshair" -> { drop(35, any.x, any.y, 500, 15 * grow); drop(35, any.x, any.y, 15 * grow, 250); }
            case "quadrants" -> drop(60, 250 + 500 * random.nextInt(2), 125 + 250 * random.nextInt(2), 250, 125);
            case "mines" -> { if (ticks % 4 == 0) hazards.add(new Hazard(random.nextInt(1000), random.nextInt(500), 14, 14, -1)); }
            case "draw" -> {
                if (ticks % (1 + ticks / 30) == 0) pick = any;
                if (ticks >= 200) { for (Dot p : alive) if (p != pick && pick != null && pick.alive) kill(p); }
            }
            case "duels" -> {
                if (ticks % 6 != 0) return;
                Dot other = alive.stream().filter(p -> p != any)
                    .min(Comparator.comparingDouble(p -> Math.hypot(p.x - any.x, p.y - any.y))).orElse(any);
                kill(random.nextBoolean() ? any : other);
            }
            case "colors" -> {
                if (ticks % 80 == 1) safeColor = random.nextInt(4);
                if (ticks % 80 == 70) for (Dot p : alive) if (tile(p.x, p.y) != safeColor) kill(p);
            }
            case "hotpotato" -> {
                if (pick == null || !pick.alive) pick = any;
                else if (ticks % 50 == 0) kill(pick);
                else if (ticks % 7 == 0) pick = any;
            }
            case "sudden" -> { if (ticks % Math.max(1, 100 / left) == 0) kill(any); }
        }
        for (Iterator<Hazard> it = hazards.iterator(); it.hasNext(); ) {
            Hazard h = it.next();
            if (h.timer > 0) h.timer--;
            if (h.timer > 0) continue;
            boolean hit = false;
            for (Dot p : alive) if (p.alive && h.hits(p)) { kill(p); hit = true; }
            if (h.timer == 0 || hit) it.remove();
        }
    }

    private void drop(int every, double x, double y, double w, double h) {
        if (ticks % every == 0) hazards.add(new Hazard(x, y, w, h, 20));
    }

    static int tile(double x, double y) { return ((int) (x / 100) + (int) (y / 100) * 3) % 4; }

    private void wander(Dot d) {
        if (random.nextInt(20) == 0) {
            double a = random.nextDouble() * Math.PI * 2;
            d.dx = Math.cos(a) * 2; d.dy = Math.sin(a) * 2;
        }
        d.x = Math.max(15, Math.min(985, d.x + d.dx));
        d.y = Math.max(25, Math.min(485, d.y + d.dy));
    }
}
