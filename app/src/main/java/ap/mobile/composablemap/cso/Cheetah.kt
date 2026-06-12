package ap.mobile.composablemap.cso

import ap.mobile.composablemap.model.ParcelMapItem

/**
 * Cheetah merepresentasikan satu agen pencari dalam CSO.
 *
 * Dalam algoritma asli CSO, cheetah memiliki tiga strategi pergerakan:
 * 1. [hunt]     - Bergerak menuju prey terbaik (eksploitasi lokal via 2-opt swap)
 * 2. [attack]   - Lompatan agresif menuju solusi terbaik global (intensifikasi)
 * 3. [roam]     - Jelajah acak untuk keluar dari local optimum (diversifikasi)
 *
 * Setiap siklus, strategi dipilih berdasarkan probabilitas adaptif yang
 * dipengaruhi oleh posisi cheetah relatif terhadap solusi terbaik.
 */

class Cheetah (
    val parcels: List<ParcelMapItem>,
    val startAtParcel: ParcelMapItem? = null
){
    // Solusi (rute) yang sedang dipegang cheetah ini
    var currentPrey: Prey = initRandomPrey()

    /**
     * Inisialisasi rute acak sebagai posisi awal cheetah
     */
    private fun initRandomPrey(): Prey {
        val shuffled = parcels.shuffled().toMutableList()
        return Prey(shuffled, startAtParcel)
    }

//    /**
//     * STRATEGI 1 — Hunt (Berburu / eksploitasi lokal)
//     * Cheetah mencoba memperbaiki rute saat ini dengan menukar
//     * dua titik secara acak (2-opt swap). Jika hasil lebih baik, diterima.
//     *
//     * Intensitas: [steps] kali percobaan swap
//     */
//    fun hunt(steps: Int = 3): Cheetah {
//        repeat(steps) {
//            val newParcels = currentPrey.parcels.toMutableList()
//            val startIdx = if (startAtParcel != null) 1 else 0
//            if (newParcels.size - startIdx < 2) return@repeat
//
//            val i = (startIdx until newParcels.size - 1).random()
//            val j = (i + 1 until newParcels.size).random()
//
//            // 2-opt: balik segmen antara i dan j
//            val segment = newParcels.subList(i, j + 1).reversed()
//            for (k in segment.indices) {
//                newParcels[i + k] = segment[k]
//            }
//
//            val newDist = Prey.totalDistance(newParcels)
//            if (newDist < currentPrey.distance) {
//                currentPrey = Prey(newParcels, startAtParcel)
//            }
//        }
//        return this
//    }
//
//    /**
//     * STRATEGI 2 — Attack (Serang / intensifikasi global)
//     * Cheetah meniru sebagian pola dari solusi terbaik global.
//     * Mengambil segmen acak dari [globalBest] dan menyisipkannya
//     * ke rute saat ini (order crossover sederhana).
//     */
//    fun attack(globalBest: Prey): Cheetah {
//        val n = parcels.size
//        if (n < 3) return this
//
//        val startIdx = if (startAtParcel != null) 1 else 0
//        val segLen = (1..(n / 3).coerceAtLeast(1)).random()
//        val segStart = (startIdx until (n - segLen).coerceAtLeast(startIdx + 1)).random()
//
//        // Ambil segmen dari globalBest
//        val segment = globalBest.parcels.subList(segStart, segStart + segLen)
//
//        // Bangun rute baru: segment dulu, sisanya dari currentPrey (urutan relatif dijaga)
//        val remaining = currentPrey.parcels.filter { p ->
//            segment.none { it.id == p.id }
//        }.toMutableList()
//
//        val newParcels = mutableListOf<ParcelMapItem>()
//        if (startAtParcel != null) {
//            // Pastikan startAtParcel tetap di depan
//            newParcels.add(startAtParcel)
//            val segFiltered = segment.filter { it.id != startAtParcel.id }
//            val remFiltered = remaining.filter { it.id != startAtParcel.id }
//            newParcels.addAll(segFiltered)
//            newParcels.addAll(remFiltered)
//        } else {
//            newParcels.addAll(segment)
//            newParcels.addAll(remaining)
//        }
//
//        if (newParcels.size == parcels.size) {
//            val newDist = Prey.totalDistance(newParcels)
//            if (newDist < currentPrey.distance) {
//                currentPrey = Prey(newParcels, startAtParcel)
//            }
//        }
//        return this
//    }
//
//    /**
//     * STRATEGI 3 — Roam (Jelajah / diversifikasi)
//     * Cheetah bergerak acak jauh dari posisi saat ini untuk
//     * menghindari local optimum. Mengacak sebagian besar rute.
//     */
//    fun roam(): Cheetah {
//        val startIdx = if (startAtParcel != null) 1 else 0
//        val newParcels = currentPrey.parcels.toMutableList()
//        val subList = newParcels.subList(startIdx, newParcels.size).shuffled()
//        for (i in subList.indices) {
//            newParcels[startIdx + i] = subList[i]
//        }
//        // Roam selalu diterima (eksplorasi tanpa filter)
//        currentPrey = Prey(newParcels, startAtParcel)
//        return this
//    }

    /**
     * HUNT v2 — 2-opt exhaustive
     * Mencoba semua kombinasi pasangan (i, j), menerima swap pertama
     * yang menghasilkan perbaikan (first-improvement strategy).
     * Diulang hingga [maxPass] kali atau tidak ada perbaikan.
     */
    fun hunt(maxPass: Int = 2): Cheetah {
        val startIdx = if (startAtParcel != null) 1 else 0
        val n = currentPrey.parcels.size

        repeat(maxPass) {
            var improved = false
            val route = currentPrey.parcels.toMutableList()

            outer@ for (i in startIdx until n - 1) {
                for (j in i + 1 until n) {
                    // Hitung delta tanpa membangun ulang seluruh rute
                    // Delta 2-opt: hilangkan edge (i-1,i) dan (j,j+1),
                    // ganti dengan (i-1,j) dan (i,j+1)
                    val prev = if (i > 0) i - 1 else n - 1
                    val next = if (j < n - 1) j + 1 else 0

                    val oldCost = Prey.distance(route[prev], route[i]) +
                            Prey.distance(route[j], route[next])
                    val newCost = Prey.distance(route[prev], route[j]) +
                            Prey.distance(route[i], route[next])

                    if (newCost < oldCost - 1e-10) {
                        // Balik segmen [i..j]
                        var lo = i; var hi = j
                        while (lo < hi) {
                            val tmp = route[lo]; route[lo] = route[hi]; route[hi] = tmp
                            lo++; hi--
                        }
                        currentPrey = Prey(route, startAtParcel)
                        improved = true
                        break@outer // first-improvement: langsung mulai ulang
                    }
                }
            }
            if (!improved) return this // tidak ada perbaikan, berhenti
        }
        return this
    }

    /**
     * ATTACK v2 — Greedy Segment Insert
     * Ambil segmen lebih panjang dari globalBest (hingga n/2).
     * Sisipkan ke posisi terbaik dalam rute saat ini berdasarkan
     * biaya insert minimum (nearest neighbor greedy).
     */
    fun attack(globalBest: Prey): Cheetah {
        val n = parcels.size
        if (n < 4) return this

        val startIdx = if (startAtParcel != null) 1 else 0

        // Segmen lebih panjang: antara n/4 hingga n/2
        val minSeg = (n / 4).coerceAtLeast(1)
        val maxSeg = (n / 2).coerceAtLeast(minSeg + 1)
        val segLen = (minSeg..maxSeg).random()
        val segStart = (startIdx until (globalBest.parcels.size - segLen)
            .coerceAtLeast(startIdx + 1)).random()

        val segment = globalBest.parcels.subList(segStart, segStart + segLen)

        // Sisa paket dari rute saat ini (tidak ada di segmen)
        val remaining = currentPrey.parcels.filter { p ->
            segment.none { it.id == p.id }
        }.toMutableList()

        if (startAtParcel != null) {
            remaining.removeAll { it.id == startAtParcel.id }
        }

        // Greedy insert: temukan posisi terbaik untuk menyisipkan segmen
        var bestRoute = mutableListOf<ParcelMapItem>()
        var bestDist = Double.MAX_VALUE

        val base = if (startAtParcel != null) {
            mutableListOf(startAtParcel).also { it.addAll(remaining) }
        } else remaining.toMutableList()

        // Coba sisipkan segmen di setiap posisi yang mungkin
        for (insertPos in startIdx..base.size) {
            val candidate = mutableListOf<ParcelMapItem>()
            candidate.addAll(base.subList(0, insertPos))
            candidate.addAll(segment.filter { s ->
                candidate.none { it.id == s.id } &&
                        (startAtParcel == null || s.id != startAtParcel.id)
            })
            candidate.addAll(base.subList(insertPos, base.size).filter { r ->
                candidate.none { it.id == r.id }
            })

            if (candidate.size == parcels.size) {
                val d = Prey.totalDistance(candidate)
                if (d < bestDist) {
                    bestDist = d
                    bestRoute = candidate
                }
            }
        }

        if (bestDist < currentPrey.distance && bestRoute.size == parcels.size) {
            currentPrey = Prey(bestRoute, startAtParcel)
        }
        return this
    }

    /**
     * ROAM v2 — Double-Bridge Perturbation (4-opt move)
     * Strategi klasik untuk TSP: potong rute di 4 titik acak,
     * sambung ulang dengan urutan berbeda. Hasilnya selalu berbeda
     * dari rute saat ini tapi tidak seacak full-shuffle.
     * Lebih mudah diperbaiki kembali oleh Hunt.
     */
    fun roam(): Cheetah {
        val startIdx = if (startAtParcel != null) 1 else 0
        val route = currentPrey.parcels.toMutableList()
        val n = route.size

        if (n - startIdx < 8) {
            // Fallback untuk rute pendek: 3-opt swap acak
            val i = (startIdx until n - 2).random()
            val j = (i + 1 until n - 1).random()
            val k = (j + 1 until n).random()
            val tmp = route[i]; route[i] = route[k]; route[k] = route[j]; route[j] = tmp
            currentPrey = Prey(route, startAtParcel)
            return this
        }

        // Double-bridge: bagi rute menjadi 4 segmen, sambung ulang
        val indices = (startIdx until n).shuffled().take(3).sorted()
        val a = indices[0]; val b = indices[1]; val c = indices[2]

        val seg0 = route.subList(startIdx, a)
        val seg1 = route.subList(a, b)
        val seg2 = route.subList(b, c)
        val seg3 = route.subList(c, n)

        // Sambung: seg0 + seg2 + seg1 + seg3 (pertukaran klasik)
        val newRoute = mutableListOf<ParcelMapItem>()
        if (startAtParcel != null) newRoute.add(startAtParcel)
        newRoute.addAll(seg0)
        newRoute.addAll(seg2)
        newRoute.addAll(seg1)
        newRoute.addAll(seg3)

        // Roam v2: hanya diterima jika tidak lebih buruk dari 2x jarak terbaik
        // (filter kasar agar tidak terlalu jauh dari solusi baik)
        val newDist = Prey.totalDistance(newRoute)
        if (newRoute.size == parcels.size && newDist < currentPrey.distance * 1.5) {
            currentPrey = Prey(newRoute, startAtParcel)
        }
        return this
    }
}