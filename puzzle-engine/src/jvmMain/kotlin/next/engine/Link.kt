package next.engine

import java.io.*
import java.net.*
import java.lang.Thread as Worker
import java.util.concurrent.*
import java.util.concurrent.atomic.AtomicBoolean

/** What the screen shows of a game on two phones. */
class View(val level: Level? = null, val state: IntArray = IntArray(0), val round: Int = 0, val hints: Int = 0, val undo: Boolean = false, val seconds: Int = 0, val friend: Card? = null, val linked: Boolean = false, val problem: Problem? = null, /** -1 for a calm game, else how often the level changed. */ val turn: Int = -1) {
    val solved get() = level?.let { it.kind.rules.solved(it, state) } == true
}
enum class Problem { NOT_FOUND, FULL, OTHER_VERSION, LEFT, OFFLINE }

/** One end of a game on two phones. Nothing here waits for the network: calls come from the screen, answers come through [changed]. */
interface Link {
    val role: Int; val view: View
    fun play(m: Move): Boolean
    fun back(); fun restart(); fun hint(); fun next(); fun say(n: Int); /** Free words to the friend. False when nothing was sent. */ fun write(t: String): Boolean; fun close()
}

/** A line between two phones, whatever carries it: lines of text both ways. It starts when both ends know it. */
interface Wire { fun start(); fun send(l: String); /** Says the last words, then hangs up. */ fun finish(); fun end() }
/** Where friends knock. */
interface Door { fun open(heard: (Wire, List<String>) -> Unit, lost: (Wire) -> Unit); fun close() }
/** How a friend reaches the door; it may take time and it may fail. */
interface Dial { val far: Boolean get() = false; fun call(heard: (Wire, List<String>) -> Unit, lost: (Wire) -> Unit): Wire }

/** The door of a phone on the same Wi-Fi. */
class HomeDoor(private val beat: Int = 3000, ports: IntRange = Code.PORT until Code.PORT + Code.PORTS) : Door {
    private val server: ServerSocket; val port: Int
    init { var s: ServerSocket? = null; for (p in ports) try { s = ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(p)) }; break } catch (e: IOException) {}; server = s ?: throw IOException("no free port"); port = server.localPort }
    override fun open(heard: (Wire, List<String>) -> Unit, lost: (Wire) -> Unit) = Worker({ while (!server.isClosed) try { SocketWire(server.accept(), beat, heard, lost).start() } catch (e: IOException) {} }, "next-door").apply { isDaemon = true }.start()
    override fun close() { try { server.close() } catch (e: IOException) {} }
}
/** Calls a phone of the same Wi-Fi. */
class HomeDial(private val address: String, private val port: Int, private val beat: Int = 3000) : Dial {
    override fun call(heard: (Wire, List<String>) -> Unit, lost: (Wire) -> Unit): Wire { val s = Socket(); s.connect(InetSocketAddress(address, port), 3000); return SocketWire(s, beat, heard, lost) }
}

/** A line between two phones: lines of text both ways, a heartbeat, and silence means that the other one is gone. */
private class SocketWire(val socket: Socket, private val beat: Int, private val heard: (Wire, List<String>) -> Unit, private val lost: (Wire) -> Unit) : Wire {
    private val out = LinkedBlockingQueue<String>(500); private val over = AtomicBoolean(false)
    override fun start() {
        socket.tcpNoDelay = true; socket.soTimeout = beat * 3
        Worker({ try { val w = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8)); while (!over.get()) { val l = out.poll(beat.toLong(), TimeUnit.MILLISECONDS) ?: "PING"; if (l == END) break; w.write(l); w.write("\n"); w.flush() } } catch (e: IOException) {} catch (e: InterruptedException) {}; end() }, "next-write").apply { isDaemon = true }.start()
        Worker({ try { val r = InputStreamReader(socket.getInputStream(), Charsets.UTF_8).buffered(); while (!over.get()) { val l = line(r) ?: break; if (l != "PING") heard(this, Talk.parts(l)) } } catch (e: IOException) {}; end() }, "next-read").apply { isDaemon = true }.start()
    }
    /** Never reads more than a message may hold, whatever the other side sends. */
    private fun line(r: Reader): String? { val b = StringBuilder(); while (true) { val c = r.read(); if (c < 0) return null; if (c == 10) return b.toString(); if (b.length >= Talk.LONGEST) throw IOException("too long"); b.append(c.toChar()) } }
    override fun send(l: String) { if (!out.offer(l)) end() }
    override fun finish() { out.offer(END) }
    override fun end() { if (over.compareAndSet(false, true)) { try { socket.close() } catch (e: IOException) {}; lost(this) } }
    private companion object { const val END = "\u0000" }
}

/** The one who invites. This phone keeps the board, and it is always Huh. */
class Host(private val me: Card, private val pack: String, first: Level, private val draw: () -> Level, private val door: Door, private val said: (Int) -> Unit = {}, private val wrote: (String) -> Unit = {}, private val changed: () -> Unit) : Link {
    override val role = 1
    private val room = Room(first); private var wire: Wire? = null; private var friend: Card? = null; private var key = ""; private var ack = 0; private var began = System.nanoTime(); private var started = false; private var problem: Problem? = null; private var closed = false; private val gate = Chat.Gate()
    /** On the same Wi-Fi. */
    constructor(me: Card, pack: String, first: Level, draw: () -> Level, beat: Int = 3000, ports: IntRange = Code.PORT until Code.PORT + Code.PORTS, said: (Int) -> Unit = {}, wrote: (String) -> Unit = {}, changed: () -> Unit) : this(me, pack, first, draw, HomeDoor(beat, ports), said, wrote, changed)
    val port get() = (door as? HomeDoor)?.port ?: 0
    @Volatile override var view = View(); private set
    init { show(); door.open(::heard, ::lost) }
    private fun seconds() = ((System.nanoTime() - began) / 1_000_000_000).toInt()
    /** The screen always gets a finished picture, never a board that is being changed. */
    private fun show() { view = View(if (started) room.level else null, room.state, room.round, room.hints, room.canUndo, seconds(), friend, wire != null, problem, room.turn) }
    private fun tell() { show(); if (started) wire?.send(room.moment(seconds(), ack).encode()); changed() }

    @Synchronized private fun heard(w: Wire, p: List<String>) {
        if (closed) return
        if (p[0] == "HELLO") {
            val back = p.getOrNull(3).orEmpty()
            if (p.getOrNull(1) != pack) { w.send(Talk.line("NO", Problem.OTHER_VERSION.name)); w.finish(); return }
            // The friend who lost the line comes back with the key and finds the same board. Nobody else can take the seat.
            if (key.isNotEmpty() && back != key) { w.send(Talk.line("NO", Problem.FULL.name)); w.finish(); return }
            if (key.isEmpty()) key = java.util.UUID.randomUUID().toString()
            val old = wire; wire = w; ack = 0; friend = Card.decode(p.getOrNull(2).orEmpty()); problem = null; if (old !== w) old?.end()
            w.send(Talk.line("WELCOME", me.encode(), key)); tell(); return
        }
        if (w !== wire) return
        when (p[0]) {
            "MOVE" -> { val n = p.getOrNull(1)?.toIntOrNull() ?: return; val a = p.getOrNull(2)?.toIntOrNull() ?: return; val b = p.getOrNull(3)?.toIntOrNull() ?: return; val round = p.getOrNull(4)?.toIntOrNull() ?: return
                // A wish that comes twice is read once; a wish for the level before is not played on this one.
                if (n > ack) { ack = n; if (started && round == room.round) room.play(2, Move(a, b)) }; tell() }
            "BACK" -> if (started && room.back()) tell()
            "RESTART" -> if (started && room.restart()) tell()
            "HINT" -> if (started && room.hint()) tell()
            "NEXT" -> onward(p.getOrNull(1)?.toIntOrNull() ?: return)
            "SAY" -> p.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..99 }?.let(said)
            "TEXT" -> Chat.clean(p.getOrNull(1).orEmpty())?.takeIf { gate.pass(System.nanoTime() / 1_000_000) }?.let(wrote)
            "BYE" -> { key = ""; problem = Problem.LEFT; wire = null; w.end(); show(); changed() }
        }
    }
    @Synchronized private fun lost(w: Wire) { if (w === wire) { wire = null; show(); changed() } }
    private fun onward(from: Int) { if (started && room.solved && room.next(from, draw())) { began = System.nanoTime(); tell() } }

    /** Both are here: the first board opens. */
    @Synchronized fun begin(changing: Boolean = false) { if (!started && wire != null) { started = true; room.turn = if (changing) 0 else -1; began = System.nanoTime(); tell() } }
    /** The time of a changing level is over. Never while the friend is away, never after a win. */
    @Synchronized fun change(from: Int): Boolean { if (!started || wire == null || !room.change(from, draw())) return false; began = System.nanoTime(); tell(); return true }
    @Synchronized override fun play(m: Move): Boolean = started && room.play(1, m).also { if (it) tell() }
    @Synchronized override fun back() { if (room.back()) tell() }
    @Synchronized override fun restart() { if (room.restart()) tell() }
    @Synchronized override fun hint() { if (room.hint()) tell() }
    @Synchronized override fun next() = onward(room.round)
    @Synchronized override fun say(n: Int) { wire?.send(Talk.line("SAY", n)) }
    @Synchronized override fun write(t: String): Boolean { val c = Chat.clean(t) ?: return false; val w = wire ?: return false; w.send(Talk.line("TEXT", c)); return true }
    @Synchronized override fun close() { if (closed) return; closed = true; wire?.let { it.send(Talk.line("BYE")); it.finish() }; wire = null; door.close() }
}

/** The proof that a place in a game is ours. Kept by the phone, it opens the same game again even after the app was closed. */
open class Seat(open var key: String = "")

/** The friend. This phone is always Aha. It shows its own steps at once, and the board of the host always wins. */
class Guest(private val me: Card, private val pack: String, private val find: (String) -> Level?, private val dial: Dial, private val pause: Long = 1000, private val said: (Int) -> Unit = {}, private val wrote: (String) -> Unit = {}, private val seat: Seat = Seat(), private val changed: () -> Unit) : Link {
    /** On the same Wi-Fi. */
    constructor(me: Card, pack: String, address: String, port: Int, find: (String) -> Level?, beat: Int = 3000, pause: Long = 1000, said: (Int) -> Unit = {}, wrote: (String) -> Unit = {}, seat: Seat = Seat(), changed: () -> Unit) : this(me, pack, find, HomeDial(address, port, beat), pause, said, wrote, seat, changed)
    override val role = 2
    private var wire: Wire? = null; private var ready = false; private var friend: Card? = null; private var key by seat::key; private var seq = 0; private var guess: Guess? = null; private var last: Moment? = null; private var problem: Problem? = null; private var tries = 0
    @Volatile private var closed = false; @Volatile override var view = View(); private set
    private val gone = Object(); private val gate = Chat.Gate()
    init { Worker({ while (!closed) {
        try {
            val w = dial.call(::heard, ::lost)
            synchronized(this) { if (closed) { w.end(); return@Worker }; wire = w }
            w.start(); w.send(Talk.line("HELLO", pack, me.encode(), key))
            synchronized(gone) { while (synchronized(this) { wire === w }) gone.wait(500) }
        } catch (e: Denied) { synchronized(this) { problem = if (key.isEmpty()) Problem.NOT_FOUND else Problem.LEFT; closed = true; show() }; changed() } catch (e: IOException) { synchronized(this) { if (++tries >= 3 && key.isEmpty()) problem = if (dial.far) Problem.OFFLINE else Problem.NOT_FOUND; show() }; changed() } catch (e: InterruptedException) { return@Worker }
        if (!closed) try { Worker.sleep(pause) } catch (e: InterruptedException) { return@Worker }
    } }, "next-guest").apply { isDaemon = true }.start() }
    private fun show() { val m = last; val g = guess; view = View(g?.level, g?.state ?: IntArray(0), m?.round ?: 0, m?.hints ?: 0, m?.undo ?: false, m?.seconds ?: 0, friend, ready, problem, m?.turn ?: -1) }
    @Synchronized private fun heard(w: Wire, p: List<String>) {
        if (w !== wire || closed) return
        when (p[0]) {
            "WELCOME" -> { friend = Card.decode(p.getOrNull(1).orEmpty()); key = p.getOrNull(2).orEmpty(); ready = true; problem = null; tries = 0; seq = 0; guess?.forget() }
            "STATE" -> { val m = Moment.decode(p) ?: return; val before = last
                if (guess == null || before == null || m.round != before.round || m.level != before.level) guess = find(m.level)?.let { Guess(it) }
                if (guess == null) problem = Problem.OTHER_VERSION else if (guess!!.hear(m)) last = m }
            "SAY" -> { p.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..99 }?.let(said); return }
            "TEXT" -> { Chat.clean(p.getOrNull(1).orEmpty())?.takeIf { gate.pass(System.nanoTime() / 1_000_000) }?.let(wrote); return }
            "NO" -> { problem = Problem.entries.firstOrNull { it.name == p.getOrNull(1) } ?: Problem.FULL; closed = true }
            "BYE" -> { problem = Problem.LEFT; closed = true }
            else -> return
        }
        show(); changed()
    }
    private fun lost(w: Wire) { synchronized(this) { if (w !== wire) return; wire = null; ready = false; guess?.forget(); show() }; synchronized(gone) { gone.notifyAll() }; changed() }
    @Synchronized override fun play(m: Move): Boolean { val g = guess ?: return false; if (!ready || !g.wish(seq + 1, m)) return false; seq++; wire?.send(Talk.line("MOVE", seq, m.a, m.b, last?.round ?: 0)); show(); return true }
    @Synchronized private fun ask(vararg a: Any) { if (ready) wire?.send(Talk.line(*a)) }
    override fun back() = ask("BACK"); override fun restart() = ask("RESTART"); override fun hint() = ask("HINT"); override fun next() = ask("NEXT", view.round); override fun say(n: Int) = ask("SAY", n)
    @Synchronized override fun write(t: String): Boolean { val c = Chat.clean(t) ?: return false; val w = wire?.takeIf { ready } ?: return false; w.send(Talk.line("TEXT", c)); return true }
    override fun close() { synchronized(this) { closed = true; wire?.let { it.send(Talk.line("BYE")); it.finish() }; wire = null }; synchronized(gone) { gone.notifyAll() } }
}

/** The addresses of this phone that a friend on the same Wi-Fi can reach, the best one first. */
fun homes(): List<String> = try {
    NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback && !it.isPointToPoint && !it.name.startsWith("rmnet") && !it.name.startsWith("dummy") }
        .sortedBy { n -> listOf("wlan", "ap", "swlan", "eth").indexOfFirst { n.name.startsWith(it) }.let { if (it < 0) 9 else it } }
        .flatMap { n -> n.inetAddresses.toList().filter { it is Inet4Address && it.isSiteLocalAddress }.map { it.hostAddress.orEmpty() } }
} catch (e: SocketException) { emptyList() }
