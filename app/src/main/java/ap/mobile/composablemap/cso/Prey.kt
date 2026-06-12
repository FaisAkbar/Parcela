package ap.mobile.composablemap.cso

import ap.mobile.composablemap.model.ParcelMapItem
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Prey merepresentasikan satu solusi rute pengiriman dalam CSO.
 * Dalam analogi cheetah: prey adalah "mangsa" yang dikejar oleh cheetah.
 * Semakin kecil nilai [distance], semakin dekat/mudah mangsa ditangkap
 * (semakin baik solusinya).
 */

class Prey (
    val parcels: MutableList<ParcelMapItem>,
    val startAtParcel: ParcelMapItem? = null
){
    var distance: Double = 0.0

    init {
        // Pastikan paket awal selalu di posisi pertama jika ditentukan
        if (startAtParcel != null) {
            val filtered = parcels.filterNot { it.id == startAtParcel.id }
            parcels.clear()
            parcels.add(startAtParcel)
            parcels.addAll(filtered)
        }
        computeDistance()
    }

    /**
     * Hitung total jarak rute saat ini
     */
    fun computeDistance(): Double {
        var total = 0.0
        for (i in 1 until parcels.size) {
            total += distance(parcels[i], parcels[i - 1])
        }
        distance = total
        return distance
    }

    /**
     * Salin solusi ini ke objek Prey baru (deep copy)
     */
    fun copy(): Prey {
        return Prey(parcels.toMutableList(), startAtParcel)
    }

    fun getDuration(): Float {
        // Asumsi: kecepatan 10 kph, handover 10 menit per paket
        return ((distance.times(110.574f) / 10f) + (parcels.size * 10f / 60f)).toFloat()
    }

    companion object {
        fun distance(a: ParcelMapItem, b: ParcelMapItem): Double {
            return sqrt((a.lat - b.lat).pow(2) + (a.lng - b.lng).pow(2))
        }

        fun totalDistance(route: List<ParcelMapItem>): Double {
            var total = 0.0
            for (i in 1 until route.size) {
                total += distance(route[i], route[i - 1])
            }
            return total
        }
    }
}