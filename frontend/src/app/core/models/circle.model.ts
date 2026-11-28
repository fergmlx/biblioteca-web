export type Circle = {
  id: string
  name: string
  topic: string
  day: string
  time: string
  capacity: number
  enrolledBase: number
  start: string
  end: string
  description: string
  bookId: string | null
  active: boolean
}

export type Enrollment = {
  id: string
  userId: string
  circleId: string
  date: string
  status: "Pendiente" | "Activa" | "Cancelada"
}
