export type Role = 'ADMIN' | 'USER'

export type BookingStatus =
  | 'PENDING'
  | 'CONFIRMED'
  | 'REJECTED'
  | 'CANCELLED'
  | 'COMPLETED'

export interface Car {
  id: number
  carName: string
  brand: string
  model: string
  registrationNumber: string
  description: string
  pricePerHour: number
  imageUrl: string
  seatingCapacity: number
  fuelType: string
  transmission: string
  active: boolean
  createdAt?: string
}

export interface Booking {
  id: number
  carId: number
  carName: string
  carBrand: string
  carModel: string
  userEmail: string
  pickupDatetime: string
  returnDatetime: string
  totalHours: number
  billableHours: number
  pricePerHourSnapshot: number
  totalPrice: number
  bookingStatus: BookingStatus
  createdAt: string
}

export interface UserProfile {
  id: number
  fullName: string
  email: string
  phone: string
  role: Role
  createdAt: string
}

export interface AdminStats {
  totalCars: number
  availableCars: number
  totalCustomers: number
  totalBookings: number
  pendingBookings: number
  confirmedBookings: number
  completedBookings: number
  cancelledBookings: number
  revenue: number
}

export interface BookedSlot {
  start: string
  end: string
}

export interface AuthResponse {
  message: string
  user: UserProfile | null
}

export interface ChatbotResponse {
  reply: string
}

export interface CarFormValues {
  carName: string
  brand: string
  model: string
  registrationNumber: string
  description: string
  pricePerHour: number
  imageUrl: string
  seatingCapacity: number
  fuelType: string
  transmission: string
  active: boolean
}
