package ap.mobile.composablemap.cso

import ap.mobile.composablemap.model.ParcelMapItem
import ap.mobile.composablemap.optimizer.Delivery
import ap.mobile.composablemap.optimizer.IOptimizer

/**
 * CheetahGroup mengimplementasikan Cheetah Search Optimization (CSO)
 * untuk masalah optimasi rute pengiriman paket (TSP variant).
 *
 * Referensi adaptasi CSO untuk TSP:
 * Klein, C.E. et al. (2018). "Cheetah Based Optimization Algorithm:
 * A Novel Swarm Intelligence Paradigm." EXPERT SYSTEMS.
 *
 * ─── Tiga fase per siklus ───────────────────────────────────────────
 *  Hunt   : eksploitasi lokal via 2-opt swap (perbaikan bertahap)
 *  Attack : intensifikasi via order crossover dengan solusi terbaik global
 *  Roam   : diversifikasi acak untuk keluar dari local optimum
 *
 * ─── Probabilitas adaptif ───────────────────────────────────────────
 *  pHunt   = 0.5  (selalu coba perbaiki dulu)
 *  pAttack = 0.3  (30% chance meniru global best)
 *  pRoam   = 0.2  (20% chance eksplorasi acak)
 *  Probabilitas ini tetap karena domain diskrit (TSP); pada domain
 *  kontinu biasanya disesuaikan dengan jarak ke global best.
 */

/**
 * CheetahGroup v2 — Modifikasi CSO dengan:
 *
 * 1. ELITE MEMORY: menyimpan top-K solusi terbaik (bukan hanya 1 globalBest).
 *    Saat Attack, cheetah memilih secara acak dari elite pool,
 *    bukan selalu dari satu globalBest yang sama. Ini mencegah
 *    seluruh populasi konvergen ke satu titik terlalu cepat.
 *
 * 2. PROBABILITAS ADAPTIF: pHunt meningkat saat mendekati konvergensi
 *    (eksploitasi lebih banyak), pRoam meningkat saat stuck
 *    (diversifikasi lebih banyak). Mirip dengan mekanisme adaptif
 *    pada CSO kontinu tapi diadaptasi untuk domain diskrit.
 *
 * 3. RESTART MEKANISME: jika konvergensi tercapai tapi siklus masih sisa,
 *    lakukan partial restart — setengah populasi di-reinisialisasi
 *    dari elite pool, setengah lagi di-roam dari posisi saat ini.
 */

//class CheetahGroup (
//    val parcels: List<ParcelMapItem>,
//    numCheetahs: Int = 10,
//    val cycleLimit: Int = 100,
//    val cycleConvergence: Int = 30,
//    val pHunt: Double = 0.5,
//    val pAttack: Double = 0.3,
//    // pRoam = 1 - pHunt - pAttack = 0.2
//    val progress: (Float) -> Unit,
//    val report: (cycle: Int, fitness: Double) -> Unit,
//    val startAtParcel: ParcelMapItem? = null
//) : IOptimizer {
//    override var bestCycle: Int = 0
//        private set
//    override var fitness: Double = 0.0
//        private set
//
//    private val cheetahs = mutableListOf<Cheetah>()
//
//    init {
//        repeat(numCheetahs) {
//            cheetahs.add(Cheetah(parcels, startAtParcel))
//        }
//    }
//
//    override suspend fun compute(): Delivery {
//        // Inisialisasi global best dari populasi awal
//        var globalBest: Prey = cheetahs.minByOrNull { it.currentPrey.distance }!!.currentPrey.copy()
//        var convergence = 0
//
//        for (cycle in 1..cycleLimit) {
//            val lastBestDistance = globalBest.distance
//
//            for (cheetah in cheetahs) {
//                val r = Math.random()
//
//                when {
//                    // Hunt: eksploitasi lokal
//                    r < pHunt -> {
//                        cheetah.hunt(steps = 3)
//                    }
//                    // Attack: intensifikasi menuju global best
//                    r < pHunt + pAttack -> {
//                        cheetah.attack(globalBest)
//                        cheetah.hunt(steps = 1) // polish setelah attack
//                    }
//                    // Roam: diversifikasi acak
//                    else -> {
//                        cheetah.roam()
//                        cheetah.hunt(steps = 2) // coba perbaiki setelah roam
//                    }
//                }
//
//                // Update global best jika cheetah ini menemukan solusi lebih baik
//                if (cheetah.currentPrey.distance < globalBest.distance) {
//                    globalBest = cheetah.currentPrey.copy()
//                    this.bestCycle = cycle
//                    this.fitness = globalBest.distance
//                }
//            }
//
//            // Cek konvergensi
//            if (globalBest.distance < lastBestDistance) {
//                convergence = 0
//            } else {
//                convergence++
//            }
//
//            report(cycle, globalBest.distance)
//            progress(cycle.toFloat() / cycleLimit.toFloat())
//
//            if (convergence >= cycleConvergence) {
//                println("CSO CONVERGE! at cycle: ${this.bestCycle}, fitness: ${this.fitness}")
//                break
//            }
//
//            println("CSO Cycle $cycle | best: ${"%.6f".format(globalBest.distance)}")
//        }
//
//        return Delivery(
//            parcels = globalBest.parcels,
//            distance = globalBest.distance.times(110.574).toFloat(),
//            duration = globalBest.getDuration()
//        )
//    }
//}
class CheetahGroup(
    val parcels: List<ParcelMapItem>,
    numCheetahs: Int = 10,
    val cycleLimit: Int = 100,
    val cycleConvergence: Int = 30,
    val eliteSize: Int = 3,       // jumlah solusi elite yang disimpan
    val progress: (Float) -> Unit,
    val report: (cycle: Int, fitness: Double) -> Unit,
    val startAtParcel: ParcelMapItem? = null
) : IOptimizer {

    override var bestCycle: Int = 0
        private set
    override var fitness: Double = 0.0
        private set

    private val cheetahs = mutableListOf<Cheetah>()

    // Elite memory: top-K solusi terbaik yang pernah ditemukan
    private val elitePool = mutableListOf<Prey>()

    init {
        repeat(numCheetahs) {
            cheetahs.add(Cheetah(parcels, startAtParcel))
        }
        // Isi elite pool awal dari populasi inisialisasi
        cheetahs.sortedBy { it.currentPrey.distance }
            .take(eliteSize)
            .forEach { elitePool.add(it.currentPrey.copy()) }
    }

    /**
     * Update elite pool dengan solusi baru jika lebih baik dari yang ada
     */
    private fun updateElite(candidate: Prey) {
        // Tambah jika pool belum penuh
        if (elitePool.size < eliteSize) {
            elitePool.add(candidate.copy())
            elitePool.sortBy { it.distance }
            return
        }
        // Ganti yang terburuk jika candidate lebih baik
        val worst = elitePool.maxByOrNull { it.distance } ?: return
        if (candidate.distance < worst.distance) {
            elitePool.remove(worst)
            elitePool.add(candidate.copy())
            elitePool.sortBy { it.distance }
        }
    }

    override suspend fun compute(): Delivery {
        var globalBest: Prey = elitePool.first()
        var convergence = 0
        var stallCount = 0  // hitung berapa siklus tanpa perbaikan apapun

        for (cycle in 1..cycleLimit) {
            val lastBestDistance = globalBest.distance

            // Probabilitas adaptif berdasarkan kondisi konvergensi
            // Semakin lama stuck → pRoam naik untuk diversifikasi
            val roamBoost = (stallCount / 10.0).coerceAtMost(0.3)
            val pHunt   = (0.5 - roamBoost / 2).coerceAtLeast(0.2)
            val pAttack = 0.3
            // pRoam = 1 - pHunt - pAttack (otomatis naik saat stuck)

            for (cheetah in cheetahs) {
                val r = Math.random()

                when {
                    r < pHunt -> {
                        // Hunt: 2-opt exhaustive
                        cheetah.hunt(maxPass = 2)
                    }
                    r < pHunt + pAttack -> {
                        // Attack: pilih dari elite pool (bukan hanya globalBest)
                        val eliteTarget = elitePool.random()
                        cheetah.attack(eliteTarget)
                        cheetah.hunt(maxPass = 1)
                    }
                    else -> {
                        // Roam: double-bridge perturbation
                        cheetah.roam()
                        cheetah.hunt(maxPass = 2) // perbaiki setelah roam
                    }
                }

                // Update elite pool dan global best
                updateElite(cheetah.currentPrey)
                if (cheetah.currentPrey.distance < globalBest.distance) {
                    globalBest = cheetah.currentPrey.copy()
                    this.bestCycle = cycle
                    this.fitness = globalBest.distance
                    stallCount = 0
                }
            }

            // Update global best dari elite pool (siapa tahu ada yang baru)
            elitePool.firstOrNull()?.let {
                if (it.distance < globalBest.distance) {
                    globalBest = it.copy()
                    this.bestCycle = cycle
                    this.fitness = globalBest.distance
                }
            }

            // Cek konvergensi
            if (globalBest.distance < lastBestDistance - 1e-10) {
                convergence = 0
            } else {
                convergence++
                stallCount++
            }

            report(cycle, globalBest.distance)
            progress(cycle.toFloat() / cycleLimit.toFloat())

            // Partial restart jika terlalu lama konvergen
            if (convergence >= cycleConvergence) {
                val remainingCycles = cycleLimit - cycle
                if (remainingCycles > 10) {
                    println("CSO v2: Partial restart at cycle $cycle, $remainingCycles cycles left")
                    // Reinisialisasi setengah cheetah terburuk
                    val sorted = cheetahs.sortedBy { it.currentPrey.distance }
                    val toReset = sorted.takeLast(cheetahs.size / 2)
                    toReset.forEach { cheetah ->
                        // 50% reinit dari elite, 50% full random
                        if (Math.random() < 0.5) {
                            cheetah.currentPrey = elitePool.random().copy()
                            cheetah.roam()
                        } else {
                            cheetah.currentPrey = Prey(
                                parcels.shuffled().toMutableList(),
                                startAtParcel
                            )
                        }
                    }
                    convergence = 0
                    // stallCount dibiarkan terus naik agar pRoam tetap tinggi
                } else {
                    println("CSO v2 CONVERGE! at cycle: ${this.bestCycle}, fitness: ${"%.6f".format(this.fitness)}")
                    break
                }
            }

            println("CSO v2 Cycle $cycle | best: ${"%.6f".format(globalBest.distance)} | stall: $stallCount | pRoam: ${"%.2f".format(1.0 - pHunt - pAttack)}")
        }

        return Delivery(
            parcels = globalBest.parcels,
            distance = globalBest.distance.times(110.574).toFloat(),
            duration = globalBest.getDuration()
        )
    }
}