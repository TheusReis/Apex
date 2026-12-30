package com.apex.app.features.cinema

import androidx.compose.ui.graphics.ImageBitmap

import apex.composeapp.generated.resources.*

// Resolve by the actual print, including alternate IDs of the same series.
internal enum class Story(val create: (ImageBitmap) -> LivingScene) {
    Jet({ TomcatFlight() }), Ring({ MountainRing() }), Boxing(::BoxingMotion), Hawkins(::HawkinsMotion), Winden(::WindenMotion),
    Throne(::ThroneMotion), Notebook(::NotebookMotion), Leaf(::LeafMotion), Stars({ FourStars() }),
    Watch(::WatchMotion), Delivery(::DeliveryMotion), Mansion(::MansionMotion),
    Portal(::PortalMotion),
    Donut(::DonutMotion),
    Pineapple(::PineappleMotion),
    Guitar(::GuitarMotion),
    Razor(::RazorMotion),
    Wolf(::WolfMotion),
    Wave(::WaveMotion),
    Bebop(::BebopMotion),
    Jungle(::JungleMotion),
    Road(::RoadMotion),
    Wizard({ WizardMotion() }),
    Chemistry(::ChemistryMotion),
    Sheriff(::SheriffMotion),
    Raven(::RavenMotion),
    Alchemy(::AlchemyMotion),
    Saw(::SawMotion),
    Crescent(::CrescentMotion),
    Capture(::CaptureMotion),
    Elevator(::ElevatorMotion),
    TimeCar(::TimeCarMotion),
    Fossil(::FossilMotion),
    Barrel(::BarrelMotion),
    Sabers(::SabersMotion),
    Signal(::SignalMotion),
    Lion(::LionMotion),
    Compass(::CompassMotion),
    Speed(::SpeedMotion),
    Flag(::FlagMotion),
    Elements(::ElementsMotion),
    Fedora(::FedoraMotion),
    Mask(::MaskMotion),
    Blades(::BladesMotion),
    Hourglass(::HourglassMotion),
    Balloon(::BalloonMotion),
    Pumpkin(::PumpkinMotion),
    Haunting(::HauntingMotion),
    RedDoor(::RedDoorMotion),
    Vial(::VialMotion),
    Scout(::ScoutMotion),
    Assemble(::AssembleMotion),
    Web(::WebMotion),
    Badge(::BadgeMotion),
    Gears(::GearsMotion),
    Reactor(::ReactorMotion),
    Chrono(::ChronoMotion),
    Cassette(::CassetteMotion),
    Katana(::KatanaMotion),
    Beach(::BeachMotion),
    Zipper(::ZipperMotion),
    Shield(::ShieldMotion),
    Bridge(::BridgeMotion),
    Necklace(::NecklaceMotion),
    Slash(::SlashMotion),
    Summit(::SummitMotion),
    Saul(::SaulMotion),
    Arcade(::ArcadeMotion),
    Islands(::IslandsMotion),
    Potara(::PotaraMotion),
    Fishing(::FishingMotion),
    Mutant(::MutantMotion),
    Cloud(::CloudMotion),
    Tree(::TreeMotion),
    Banner(::BannerMotion),
    Stencil(::StencilMotion),
    Gi(::GiMotion),
    Hood(::HoodMotion),
    Blindfold(::BlindfoldMotion),
    Laundry(::LaundryMotion),
    Boiler(::BoilerMotion),
    Phone(::PhoneMotion),
    Ink(::InkMotion),
    Vault(::VaultMotion),
    Hockey(::HockeyMotion),
    Canopy(::CanopyMotion),
    Cabinet(::CabinetMotion),
    Abbey(::AbbeyMotion),
    Snow(::SnowMotion),
    Sunset(::SunsetMotion),
    Ruins(::RuinsMotion),
    Trail(::TrailMotion),
    Macro(::MacroMotion),
    Falls(::FallsMotion),
    Spy(::SpyMotion),
    Airlock(::AirlockMotion)
}

internal fun storyFor(art: WorldArt?): Story? = when (art?.sheet) {
    Res.drawable.cinema_print_0 -> when (art.index) {
        0 -> Story.TimeCar
        1 -> Story.Fossil
        2 -> Story.Wizard
        3 -> Story.Barrel
        4 -> Story.Sabers
        5 -> Story.Signal
        6 -> Story.Lion
        7 -> Story.Compass
        8 -> Story.Assemble
        9 -> Story.Web
        11 -> Story.Speed
        else -> null
    }
    Res.drawable.cinema_print_2 -> when (art.index) {
        6 -> Story.Boiler
        0 -> Story.Gears
        1 -> Story.Blades
        2 -> Story.Phone
        8 -> Story.Cabinet
        9 -> Story.Abbey
        3 -> Story.Hourglass
        4 -> Story.Balloon
        5 -> Story.Pumpkin
        7 -> Story.Haunting
        10 -> Story.RedDoor
        11 -> Story.Vial
        else -> null
    }
    Res.drawable.cinema_print_3 -> when (art.index) {
        7 -> Story.Mutant
        9 -> Story.Ink
        0 -> Story.Reactor
        1 -> Story.Shield
        2 -> Story.Bridge
        3 -> Story.Necklace
        8 -> Story.Slash
        10 -> Story.Summit
        4 -> Story.Chrono
        5 -> Story.Cassette
        6 -> Story.Katana
        11 -> Story.Chemistry
        else -> null
    }
    Res.drawable.cinema_illustrations -> when (art.index) {
        0 -> Story.Trail
        4 -> Story.Macro
        1 -> Story.Vault
        2 -> Story.Islands
        3 -> Story.Hockey
        5 -> Story.Saul
        6 -> Story.Banner
        7 -> Story.Stencil
        8 -> Story.Gi
        10 -> Story.Blindfold
        11 -> Story.Hood
        12 -> Story.Tree
        14 -> Story.Laundry
        9 -> Story.Potara
        13 -> Story.Arcade
        15 -> Story.Fishing
        else -> null
    }
    Res.drawable.cinema_print_1 -> when (art.index) {
        0 -> Story.Fedora
        5 -> Story.Airlock
        6 -> Story.Canopy
        7 -> Story.Ruins
        1 -> Story.Badge
        9 -> Story.Jungle
        11 -> Story.Road
        10 -> Story.Jet
        8 -> Story.Boxing
        3 -> Story.Ring
        else -> null
    }
    Res.drawable.cinema_print_4 -> when (art.index) {
        10 -> Story.Cloud
        8 -> Story.Flag
        3 -> Story.Sheriff
        4 -> Story.Raven
        2 -> Story.Guitar
        6 -> Story.Razor
        7 -> Story.Wolf
        1 -> Story.Hawkins
        5 -> Story.Winden
        0 -> Story.Throne
        9 -> Story.Leaf
        11 -> Story.Stars
        else -> null
    }
    Res.drawable.cinema_print_5 -> when (art.index) {
        0 -> Story.Mask
        2 -> Story.Scout
        9 -> Story.Beach
        10 -> Story.Elements
        8 -> Story.Falls
        7 -> Story.Snow
        6 -> Story.Portal
        4 -> Story.Donut
        3 -> Story.Wave
        1 -> Story.Notebook
        11 -> Story.Watch
        5 -> Story.Delivery
        else -> null
    }
    Res.drawable.cinema_print_6 -> when (art.index) {
        3 -> Story.Alchemy
        4 -> Story.Zipper
        5 -> Story.Saw
        9 -> Story.Crescent
        10 -> Story.Capture
        11 -> Story.Elevator
        1 -> Story.Pineapple
        6 -> Story.Spy
        8 -> Story.Sunset
        7 -> Story.Bebop
        0 -> Story.Mansion
        else -> null
    }
    else -> null
}
