import {
  Lightbulb,
  ParkingCircle,
  Droplets,
  Bath,
  Armchair,
  HeartPulse,
  DoorOpen,
} from 'lucide-react'

export const facilities = [
  {
    icon: Lightbulb,
    title: 'Flood Lights',
    desc: 'High-lumen LED lights for perfect night play',
  },
  {
    icon: ParkingCircle,
    title: 'Ample Parking',
    desc: 'Spacious parking for 2 & 4 wheelers',
  },
  {
    icon: Droplets,
    title: 'Drinking Water',
    desc: 'Clean & chilled RO drinking water',
  },
  {
    icon: Bath,
    title: 'Washroom',
    desc: 'Hygienic & well maintained',
  },
  {
    icon: Armchair,
    title: 'Seating Area',
    desc: 'Comfortable seating for players & visitors',
  },
  {
    icon: HeartPulse,
    title: 'First Aid',
    desc: 'On-site first aid kit & support',
  },
  {
    icon: DoorOpen,
    title: 'Changing Rooms',
    desc: 'Private changing rooms for players',
  },
]

// FacilityCard (shared component) expects { icon, name, desc }.
export const FACILITIES = facilities.map((f) => ({
  icon: f.icon,
  name: f.title,
  desc: f.desc,
}))
