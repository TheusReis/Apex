package com.apex.app.features.profiles

import com.apex.app.core.ui.ApexToastController
import apex.composeapp.generated.resources.Res
import apex.composeapp.generated.resources.profile_already_active
import org.jetbrains.compose.resources.getString

internal fun routeProfileSelection(
    profile: ApexProfile,
    isEditMode: Boolean,
    activeProfileIndex: Int? = null,
    onEditProfile: (ApexProfile) -> Unit,
    onActiveProfileSelected: (ApexProfile) -> Unit,
    onPinRequired: (ApexProfile) -> Unit,
    onProfileSelected: (ApexProfile) -> Unit,
) {
    when {
        isEditMode -> onEditProfile(profile)
        profile.profileIndex == activeProfileIndex -> onActiveProfileSelected(profile)
        profile.pinEnabled -> onPinRequired(profile)
        else -> onProfileSelected(profile)
    }
}

internal suspend fun showAlreadyActiveProfileToast(profile: ApexProfile) {
    ApexToastController.show(getString(Res.string.profile_already_active, profile.name))
}
