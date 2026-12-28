package com.example.ui.scanner

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalDining
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.models.ObjectCategory

fun resolveObjectIcon(name: String, category: ObjectCategory): ImageVector {
    val lower = name.lowercase()
    return when {
        "headphone" in lower || "earbud" in lower || "airpod" in lower -> Icons.Rounded.Headphones
        "phone" in lower || "iphone" in lower || "galaxy" in lower -> Icons.Rounded.Smartphone
        "laptop" in lower || "monitor" in lower || "keyboard" in lower || "macbook" in lower -> Icons.Rounded.Computer
        "lamp" in lower || "light" in lower -> Icons.Rounded.Lightbulb
        "remote" in lower -> Icons.Rounded.SettingsRemote
        "mug" in lower || "cup" in lower || "coffee" in lower -> Icons.Rounded.Coffee
        "bottle" in lower || "flask" in lower -> Icons.Rounded.WaterDrop
        "book" in lower || "notebook" in lower -> Icons.Rounded.MenuBook
        "plant" in lower || "flower" in lower -> Icons.Rounded.Eco
        "watch" in lower -> Icons.Rounded.Watch
        "chair" in lower || "sofa" in lower || "desk" in lower || "table" in lower -> Icons.Rounded.Chair
        else -> when (category) {
            ObjectCategory.ELECTRONICS -> Icons.Rounded.Devices
            ObjectCategory.SMARTPHONES -> Icons.Rounded.Smartphone
            ObjectCategory.FURNITURE -> Icons.Rounded.Chair
            ObjectCategory.HOME_APPLIANCES -> Icons.Rounded.Kitchen
            ObjectCategory.CLOTHING_FOOTWEAR -> Icons.Rounded.Checkroom
            ObjectCategory.WATCHES_JEWELRY -> Icons.Rounded.Watch
            ObjectCategory.KITCHEN -> Icons.Rounded.Coffee
            ObjectCategory.TOOLS -> Icons.Rounded.Build
            ObjectCategory.TOYS_GAMES -> Icons.Rounded.SportsEsports
            ObjectCategory.VEHICLES -> Icons.Rounded.DirectionsCar
            ObjectCategory.FOOD_GROCERIES -> Icons.Rounded.LocalDining
            ObjectCategory.OFFICE_EQUIPMENT -> Icons.Rounded.Computer
            ObjectCategory.SPORTS -> Icons.Rounded.FitnessCenter
            ObjectCategory.HOUSEHOLD -> Icons.Rounded.Home
            ObjectCategory.DECORATIVE -> Icons.Rounded.Palette
            ObjectCategory.PLANTS -> Icons.Rounded.Eco
            ObjectCategory.OTHER -> Icons.Rounded.AutoAwesome
        }
    }
}
