package com.ios.safari.ui.sheets

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ios.safari.R
import com.ios.safari.data.Profile
import com.ios.safari.data.Profiles
import com.ios.safari.ui.theme.SafariTheme

/** An animal a profile can wear. The art is Microsoft's Fluent Emoji (MIT). */
internal class ProfilePicture(val key: String, val label: String, val image: Int)

internal val PROFILE_PICTURES = listOf(
    ProfilePicture("fox", "Fox", R.drawable.avatar_fox),
    ProfilePicture("panda", "Panda", R.drawable.avatar_panda),
    ProfilePicture("koala", "Koala", R.drawable.avatar_koala),
    ProfilePicture("tiger", "Tiger", R.drawable.avatar_tiger),
    ProfilePicture("lion", "Lion", R.drawable.avatar_lion),
    ProfilePicture("monkey", "Monkey", R.drawable.avatar_monkey),
    ProfilePicture("frog", "Frog", R.drawable.avatar_frog),
    ProfilePicture("penguin", "Penguin", R.drawable.avatar_penguin),
    ProfilePicture("owl", "Owl", R.drawable.avatar_owl),
    ProfilePicture("unicorn", "Unicorn", R.drawable.avatar_unicorn),
    ProfilePicture("rabbit", "Rabbit", R.drawable.avatar_rabbit),
    ProfilePicture("cat", "Cat", R.drawable.avatar_cat),
    ProfilePicture("dog", "Dog", R.drawable.avatar_dog),
    ProfilePicture("bear", "Bear", R.drawable.avatar_bear),
    ProfilePicture("pig", "Pig", R.drawable.avatar_pig),
    ProfilePicture("hamster", "Hamster", R.drawable.avatar_hamster),
    ProfilePicture("cow", "Cow", R.drawable.avatar_cow),
    ProfilePicture("octopus", "Octopus", R.drawable.avatar_octopus),
    ProfilePicture("turtle", "Turtle", R.drawable.avatar_turtle),
    ProfilePicture("butterfly", "Butterfly", R.drawable.avatar_butterfly),
    ProfilePicture("dolphin", "Dolphin", R.drawable.avatar_dolphin),
    ProfilePicture("whale", "Whale", R.drawable.avatar_whale),
    ProfilePicture("dinosaur", "Dinosaur", R.drawable.avatar_dinosaur),
    ProfilePicture("chick", "Chick", R.drawable.avatar_chick),
)

/** The picture to show: the one chosen, or for a profile made before there were any, a fox for Personal and a panda for the rest. */
internal fun profilePicture(key: String, profileId: String?): ProfilePicture =
    PROFILE_PICTURES.firstOrNull { it.key == key }
        ?: PROFILE_PICTURES[if (profileId == Profiles.PERSONAL) 0 else 1]

/** The animal on a soft circle of the profile's colour. */
@Composable
internal fun ProfileAvatar(picture: ProfilePicture, color: Int, size: Dp, label: String? = null) {
    val tint = profileColor(color)
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(Brush.verticalGradient(listOf(lerp(Color.White, tint, 0.3f), lerp(Color.White, tint, 0.62f)))),
        contentAlignment = Alignment.Center
    ) {
        Image(painterResource(picture.image), label, Modifier.size(size * 0.72f))
    }
}

@Composable
internal fun ProfileAvatar(profile: Profile, size: Dp = 32.dp) =
    ProfileAvatar(profilePicture(profile.avatar, profile.id), profile.color, size)

/** Every picture, six to a row, the chosen one ringed. */
@Composable
internal fun ProfilePicturePicker(selected: ProfilePicture, color: Int, onPick: (ProfilePicture) -> Unit) {
    val accent = SafariTheme.colors.accent
    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PROFILE_PICTURES.chunked(6).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { picture ->
                    val chosen = picture.key == selected.key
                    Box(
                        Modifier.size(48.dp).clip(CircleShape)
                            .border(2.dp, if (chosen) accent else Color.Transparent, CircleShape)
                            .selectable(selected = chosen, role = Role.RadioButton) { onPick(picture) },
                        contentAlignment = Alignment.Center
                    ) { ProfileAvatar(picture, color, 40.dp, picture.label) }
                }
            }
        }
    }
}
