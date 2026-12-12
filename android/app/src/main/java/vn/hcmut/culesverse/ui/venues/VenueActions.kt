package vn.hcmut.culesverse.ui.venues

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import androidx.core.net.toUri
import vn.hcmut.culesverse.domain.model.WatchParty

/*
 * Buttons that hand over to another app (change log M-09). Each opens that app with everything filled
 * in and lets the user confirm there, so CulesVerse needs no phone or calendar permission.
 * They return false when no installed app can do it; the screen then shows a message.
 */

/** Google Maps (or the browser) with the route to the venue. */
fun openDirections(context: Context, latitude: Double, longitude: Double): Boolean =
    context.open(Intent(Intent.ACTION_VIEW, directionsUrl(latitude, longitude).toUri()))

/** Google Maps (or the browser) with a pin on the point, for the admin to check a venue's position. */
fun openMap(context: Context, latitude: Double, longitude: Double): Boolean =
    context.open(Intent(Intent.ACTION_VIEW, "https://www.google.com/maps/search/?api=1&query=$latitude,$longitude".toUri()))

/** The phone app with the number typed in; the user presses call. */
fun openDialer(context: Context, phone: String): Boolean =
    context.open(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)))

/** The calendar app with a new event for the party; it is only saved when the user presses Save. */
fun addToCalendar(context: Context, party: WatchParty): Boolean {
    val time = eventTime(party) ?: return false
    return context.open(
        Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, "${matchName(party.match)} watch party")
            .putExtra(CalendarContract.Events.EVENT_LOCATION, partyAddress(party))
            .putExtra(CalendarContract.Events.DESCRIPTION, "${party.title}\nOpen CulesVerse to check for changes or a cancellation.")
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, time.start.toEpochMilli())
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, time.end.toEpochMilli()),
    )
}

/** Android's share sheet (Zalo, Messenger, SMS...) with the party as text. */
fun shareParty(context: Context, party: WatchParty): Boolean {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText(party))
    return context.open(Intent.createChooser(send, "Share watch party"))
}

/** startActivity throws when no app handles the intent. */
private fun Context.open(intent: Intent): Boolean = runCatching { startActivity(intent) }.isSuccess
