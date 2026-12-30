package dev.efnilite.ip.shared;

import dev.efnilite.ip.IP;
import dev.efnilite.ip.api.event.ParkourBlockGenerateEvent;
import dev.efnilite.ip.api.event.ParkourFallEvent;
import dev.efnilite.ip.api.event.ParkourScoreEvent;
import dev.efnilite.ip.config.Config;
import dev.efnilite.ip.config.Locales;
import dev.efnilite.ip.config.Option;
import dev.efnilite.ip.foundation.particle.Particles;
import dev.efnilite.ip.foundation.util.Task;
import dev.efnilite.ip.generator.ParkourGenerator;
import dev.efnilite.ip.leaderboard.Leaderboard;
import dev.efnilite.ip.leaderboard.Score;
import dev.efnilite.ip.menu.ParkourOption;
import dev.efnilite.ip.player.ParkourPlayer;
import dev.efnilite.ip.player.ParkourSpectator;
import dev.efnilite.ip.player.ParkourUser;
import dev.efnilite.ip.session.Session;
import dev.efnilite.ip.world.Divider;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.scheduler.BukkitTask;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * One course that everyone runs at the same time. Nothing is removed behind a player, so whoever
 * joins starts at the beginning of the same course, and whoever falls goes back to their last
 * checkpoint. It lasts until everyone has left or the players vote for a new one.
 */
public final class SharedGenerator extends ParkourGenerator {

    private static final int CLEAR_BLOCKS = 150;
    /** Clearing far away loads chunks, which costs more than the blocks do. */
    private static final int CLEAR_CHUNKS = 2;
    /** Blocks between the end of the course and the edge of its area. */
    static final int EDGE = 600;
    /** One press on a block arrives as two clicks. */
    private static final int CLICK_TICKS = 6;
    private static final int RETURN_TICKS = 60;
    private static final int VIEW = 64;

    private static final class Run {

        private final CourseRun course = new CourseRun();
        private Instant start;
        private int total;
        private Location last;
        private int movedAt;
        private int votedAt = -CLICK_TICKS;
        /** When they were sent to the start or a checkpoint, or -1 once they have arrived. */
        private int returningSince = -1;
        private Location returningTo;
    }

    // concurrent: placeholders can be asked for from other threads
    private final Map<UUID, Run> runs = new ConcurrentHashMap<>();
    /** Blocks of earlier courses, the ones nearest to the start first. */
    private final Deque<Pos> leftovers = new ArrayDeque<>();
    private final List<Pos> placed = new ArrayList<>();

    private SharedSettings settings;
    private CourseBlocks blocks;
    private CourseVote vote;
    private Course course;
    private int leader;
    private int now;
    private int newCourseAt = -1;
    private BukkitTask clearing;

    public SharedGenerator(Session session) {
        super(session);
    }

    @Override
    public void overrideProfile() {
        // the profile belongs to the session, so it can't follow the settings of whoever joined last
        profile.set("showScoreboard", Option.OPTIONS_DEFAULTS.getOrDefault(ParkourOption.SCOREBOARD, "false"));
    }

    @Override
    public void generateFirst(Location spawn, Location block) {
        playerSpawn = spawn;
        lastStandingPlayerLocation = spawn;
        blockSpawn = block;
        startCourse();
    }

    private void startCourse() {
        settings = SharedSettings.read();
        blocks = new CourseBlocks(settings);
        vote = new CourseVote(settings.voteSeconds() * 20, settings.voteCooldown() * 20);
        newCourseAt = -1;
        leader = 0;
        runs.clear();
        leftovers.addAll(placed);
        placed.clear();

        course = new Course(ThreadLocalRandom.current().nextLong(), settings.techniques(),
                new Course.Limits(Option.MIN_Y, Option.MAX_Y, (int) (Option.BORDER_SIZE / 2) - EDGE),
                new Pos(blockSpawn.getBlockX(), blockSpawn.getBlockY(), blockSpawn.getBlockZ()),
                Heading.valueOf(Option.HEADING.name()));
        IP.log("New shared course with seed %d".formatted(course.seed));
        extend();
    }

    private void extend() {
        while (course.length() < leader + settings.ahead()) {
            List<Block> made = new ArrayList<>();
            for (Course.Placed part : course.extend()) {
                Block block = blockAt(part.pos());
                block.setBlockData(blocks.data(part), false);
                placed.add(part.pos());
                made.add(block);
            }
            showParticles(made);
            new ParkourBlockGenerateEvent(made, this, player).call();
        }
    }

    private Block blockAt(Pos pos) {
        return playerSpawn.getWorld().getBlockAt(pos.x(), pos.y(), pos.z());
    }

    private void showParticles(List<Block> made) {
        Location at = made.get(made.size() - 1).getLocation().add(0.5, 1, 0.5);
        for (ParkourPlayer viewer : getPlayers()) {
            Location from = viewer.getLocation();
            if (Boolean.TRUE.equals(viewer.particles) && from.getWorld() == at.getWorld() && from.distanceSquared(at) < VIEW * VIEW) {
                Particles.draw(at, Option.PARTICLE_DATA.speed(0.4).size(20).offsetX(0.5).offsetY(1).offsetZ(0.5), viewer.player);
            }
        }
    }

    @Override
    public void tick() {
        if (stopped) {
            task.cancel();
            return;
        }
        now++;
        getPlayers().forEach(other -> {
            updateVisualTime(other, other.selectedTime);
            other.updateScoreboard(this);
            other.player.setSaturation(20);
        });
        getSpectators().forEach(ParkourSpectator::update);
        updateActionBar();

        getPlayers().forEach(this::follow);
        if (newCourseAt >= 0 && now >= newCourseAt) {
            replaceCourse();
        } else if (now % 20 == 0) {
            finishVote(vote.check(active(), now));
        }
        clearSome();
    }

    private Run run(ParkourPlayer player) {
        return runs.computeIfAbsent(player.getUUID(), id -> {
            Run run = new Run();
            run.movedAt = now;
            run.returningSince = now; // they may have been watching from further along
            run.returningTo = playerSpawn;
            return run;
        });
    }

    private void follow(ParkourPlayer player) {
        Run run = run(player);
        Location at = player.getLocation();
        if (at.getWorld() != playerSpawn.getWorld()) {
            return;
        }
        if (!at.equals(run.last)) { // looking around counts too
            run.last = at;
            run.movedAt = now;
        }
        if (run.returningSince >= 0) {
            if (at.distanceSquared(run.returningTo) > 9 && now - run.returningSince < RETURN_TICKS) {
                return; // the teleport hasn't happened yet
            }
            run.returningSince = -1;
        }
        if (run.course.hasFallen(course, at.getY())) {
            fall(player, run);
            return;
        }

        List<Pos> under;
        if (player.player.isClimbing()) {
            under = List.of(CourseTracker.at(at.getX(), at.getY(), at.getZ()));
        } else if (player.player.isOnGround()) {
            under = CourseTracker.under(at.getX(), at.getY(), at.getZ());
        } else {
            return;
        }
        int before = run.course.score();
        int points = run.course.land(course, under);
        if (points == 0) {
            return;
        }
        if (run.start == null) {
            run.start = Instant.now();
        }
        for (int i = 1; i <= points; i++) {
            checkRewards(player, before + i, ++run.total);
        }
        if (Boolean.TRUE.equals(player.sound)) {
            player.player.playSound(at, Option.SOUND_TYPE, Option.SOUND_VOLUME, Option.SOUND_PITCH);
        }
        new ParkourScoreEvent(player).call();
        if (course.checkpoint(run.course.score()) > course.checkpoint(before)) {
            tell(player, "shared.checkpoint");
        }
        if (run.course.score() > leader) {
            leader = run.course.score();
            extend();
        }
    }

    private void fall(ParkourPlayer player, Run run) {
        new ParkourFallEvent(player).call();
        int record = record(player);
        boolean scored = run.course.score() > course.checkpoint(run.course.score());
        if (scored && Boolean.TRUE.equals(player.showFallMessage)) {
            sendFallMessage(player, run.course.score(), record, formatTime(run.start));
        }
        save(player, run);
        int checkpoint = run.course.fall(course);
        if (checkpoint == 0) {
            run.start = null;
        }
        run.returningSince = now;
        run.returningTo = checkpoint == 0 ? playerSpawn : on(checkpoint);
        player.teleport(run.returningTo);
    }

    /** The middle of a landing, looking at the next jump. */
    private Location on(int number) {
        Location at = middle(number);
        return at.setDirection(middle(number + 1).subtract(at).toVector().setY(0));
    }

    private Location middle(int number) {
        Course.Landing landing = course.landing(number);
        double x = landing.blocks().stream().mapToInt(Pos::x).average().orElseThrow();
        double z = landing.blocks().stream().mapToInt(Pos::z).average().orElseThrow();
        return new Location(playerSpawn.getWorld(), x + 0.5, landing.lowest() + 1, z + 0.5);
    }

    private int record(ParkourPlayer player) {
        Leaderboard leaderboard = getMode().getLeaderboard();
        return leaderboard == null ? 0 : leaderboard.get(player.getUUID()).score();
    }

    private void save(ParkourPlayer player, Run run) {
        Leaderboard leaderboard = getMode().getLeaderboard();
        int score = run.course.score();
        if (leaderboard == null || score <= record(player)) {
            return;
        }
        String difficulty = Double.toString(Course.level(score) / (double) SharedSettings.LEVELS).substring(0, 3);
        leaderboard.put(player.getUUID(), new Score(player.getName(), detailedTime(run.start), difficulty, score));
    }

    /** Saves the run of a player who is about to leave. */
    void leave(ParkourPlayer player) {
        Run run = runs.remove(player.getUUID());
        if (run != null) {
            save(player, run);
        }
        if (vote != null) {
            vote.leave(player.getUUID());
        }
    }

    // -= Voting =-

    private Set<UUID> active() {
        Set<UUID> active = new HashSet<>();
        for (ParkourPlayer player : getPlayers()) {
            if (now - run(player).movedAt < settings.idleSeconds() * 20) {
                active.add(player.getUUID());
            }
        }
        return active;
    }

    /** Votes for a new course, and starts the vote if there is none. */
    public void vote(ParkourPlayer player) {
        Run run = run(player);
        if (course == null || now - run.votedAt < CLICK_TICKS) {
            return;
        }
        run.votedAt = now;
        run.movedAt = now;
        if (newCourseAt >= 0) {
            tell(player, "shared.vote_passed", seconds(newCourseAt - now));
            return;
        }
        Set<UUID> active = active();
        CourseVote.Result result = vote.cast(player.getUUID(), active, now);
        String votes = Integer.toString(vote.votes(active)), needed = Integer.toString(CourseVote.needed(active.size()));
        switch (result) {
            case STARTED -> tellAll("shared.vote_started", player.getName(), votes, needed, Integer.toString(settings.voteSeconds()));
            case COUNTED -> tellAll("shared.vote_counted", player.getName(), votes, needed);
            case ALREADY -> tell(player, "shared.vote_already", votes, needed);
            case WAIT -> tell(player, "shared.vote_wait", seconds(vote.waiting(now)));
            default -> finishVote(result);
        }
    }

    private void finishVote(CourseVote.Result result) {
        if (result == CourseVote.Result.FAILED) {
            tellAll("shared.vote_failed");
        } else if (result == CourseVote.Result.PASSED) {
            if (getPlayers().size() == 1) { // nobody to warn
                replaceCourse();
                return;
            }
            newCourseAt = now + settings.warning() * 20;
            tellAll("shared.vote_passed", Integer.toString(settings.warning()));
        }
    }

    private void replaceCourse() {
        getPlayers().forEach(player -> save(player, run(player)));
        startCourse();
        for (ParkourPlayer player : getPlayers()) {
            run(player);
            player.teleport(playerSpawn);
        }
        tellAll("shared.new_course");
    }

    private static String seconds(int ticks) {
        return Integer.toString((ticks + 19) / 20);
    }

    private void tellAll(String key, String... values) {
        session.getUsers().forEach(user -> tell(user, key, values));
    }

    // not through ParkourUser#send, which would lose the buttons
    private static void tell(ParkourUser user, String key, String... values) {
        String message = Locales.getString(user.locale, key);
        user.player.sendMessage(MiniMessage.miniMessage().deserialize(message.formatted((Object[]) values)));
    }

    // -= Clearing =-

    /** @return true once there is nothing left to clear */
    private boolean clearSome() {
        World world = playerSpawn.getWorld();
        boolean urgent = !IP.getPlugin().isEnabled();
        if (urgent && Config.CONFIG.getBoolean("world.delete-on-reload")) { // the whole world goes
            leftovers.clear();
        }
        int cleared = 0, loaded = 0;
        while (!leftovers.isEmpty() && (urgent || cleared < CLEAR_BLOCKS)) {
            Pos pos = leftovers.peek();
            if (!urgent && !world.isChunkLoaded(pos.x() >> 4, pos.z() >> 4) && ++loaded > CLEAR_CHUNKS) {
                return false;
            }
            leftovers.poll();
            if (course == null || !course.contains(pos)) { // the new course can use the same place
                blockAt(pos).setType(Material.AIR, false);
                cleared++;
            }
        }
        return leftovers.isEmpty();
    }

    /** Only called when the last player has left. The course goes a bit at a time, so the server doesn't stutter. */
    @Override
    public void reset(boolean regenerate) {
        if (regenerate || stopped) {
            return;
        }
        stopped = true;
        if (IP.getPlugin().isEnabled()) {
            for (ParkourSpectator spectator : getSpectators()) {
                tell(spectator, "shared.watch_ended");
                ParkourUser.leave(spectator);
            }
        }
        runs.clear();
        if (course == null) { // it never started
            island.destroy();
            return;
        }
        course = null;
        leftovers.addAll(placed);
        placed.clear();
        if (clearSome()) {
            island.destroy();
            return;
        }
        clearing = Task.create(IP.getPlugin()).delay(1).repeat(1).execute(() -> {
            if (clearSome()) {
                clearing.cancel();
                island.destroy();
                Divider.remove(session);
            }
        }).run();
    }

    /** Finishes at once when the server stops. */
    public void finishClearing() {
        if (isClearing()) {
            clearSome();
            island.destroy();
        }
    }

    @Override
    public boolean isClearing() {
        return clearing != null && !clearing.isCancelled();
    }

    // -= Scores =-

    @Override
    public int scoreOf(ParkourUser user) {
        Run run = runOf(user);
        return run == null ? 0 : run.course.score();
    }

    @Override
    public int totalScoreOf(ParkourUser user) {
        Run run = runOf(user);
        return run == null ? 0 : run.total;
    }

    @Override
    public String formattedTimeOf(ParkourUser user) {
        Run run = runOf(user);
        return formatTime(run == null ? null : run.start);
    }

    private Run runOf(ParkourUser user) {
        return runs.get(user instanceof ParkourSpectator spectator ? spectator.closest.getUUID() : user.getUUID());
    }

    @Override
    public double getDifficultyScore() {
        return Course.level(leader) / (double) SharedSettings.LEVELS;
    }
}
