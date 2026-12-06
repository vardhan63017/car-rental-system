export type Role = 'ADMIN' | 'USER'

export type BookingStatus =
  | 'PENDING'
  | 'CONFIRMED'
  | 'REJECTED'
  | 'CANCELLED'
  | 'COMPLETED'

export type PaymentStatus =
  | 'PENDING'
  | 'SUCCESS'
  | 'FAILED'
  | 'EXPIRED'
  | 'CANCELLED'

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
  category?: string | null
  manufacturingYear?: number | null
  mileage?: string | null
  averageRating?: number | null
  reviewCount?: number | null
  active: boolean
  createdAt?: string
}

export interface CarImage {
  id: number
  carId: number
  vehicleName: string
  imageUrl: string
  viewType: string
  sourceWebsite?: string
  sourceUrl?: string
  attribution?: string
  description?: string
  displayOrder: number
}

export interface StarBucket {
  stars: number
  count: number
  percentage: number
}

export interface ReviewSummary {
  averageRating: number
  totalReviews: number
  demoReviewsCount: number
  realReviewsCount: number
  satisfactionPercentage: number
  distribution: StarBucket[]
  highlights: string[]
  drawbacks: string[]
}

export interface Review {
  id: number
  carId: number
  carName: string
  carModel: string
  reviewerName: string
  avatarInitials: string
  rating: number
  title: string
  comment: string
  helpfulCount: number
  demo: boolean
  verifiedBooking: boolean
  pros: string[]
  cons: string[]
  createdAt: string
}

export interface ReviewEligibility {
  canReview: boolean
  eligibleBookingId: number | null
  reason: string
}

export interface CarReviewsResponse {
  summary: ReviewSummary
  reviews: Review[]
  eligibility: ReviewEligibility
}

export interface Booking {
  id: number
  carId: number
  carName: string
  carBrand: string
  carModel: string
  carImageUrl?: string
  userEmail: string
  pickupDatetime: string
  returnDatetime: string
  totalHours: number
  billableHours: number
  pricePerHourSnapshot: number
  totalPrice: number
  bookingStatus: BookingStatus
  paymentId?: number
  paymentStatus?: PaymentStatus
  transactionId?: string
  upiReferenceId?: string
  createdAt: string
}

export interface PaymentResponse {
  paymentId: number
  bookingId: number
  userId: number
  carId: number
  carName: string
  carBrand: string
  carModel: string
  carImageUrl?: string
  pickupDatetime: string
  returnDatetime: string
  billableHours: number
  pricePerHourSnapshot: number
  amount: number
  upiReferenceId?: string | null
  transactionId?: string | null
  paymentMethod: string
  paymentMode: string
  paymentStatus: PaymentStatus
  bookingStatus: BookingStatus
  createdAt: string
  expiresAt: string
  completedAt?: string | null
  failureReason?: string | null
  demoNotice: string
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
  suggestions?: string[]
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
  category?: string
  manufacturingYear?: number | ''
  mileage?: string
  active: boolean
}
