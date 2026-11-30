import { Component, computed, effect, input, signal } from "@angular/core"

@Component({
  selector: "app-book-cover",
  host: { style: "display: contents" },
  templateUrl: "./book-cover.component.html",
})
export class BookCoverComponent {
  title = input.required<string>()
  color = input.required<string>()
  size = input<"small" | "medium" | "large">("medium")
  image = input<string | null | undefined>(undefined)

  imageUrl = computed(() => {
    const img = this.image()
    // Si tiene URL absoluta (http/https), usarla directo
    if (img && img.startsWith("http")) return img
    // Si no, buscar por título en Open Library
    const q = encodeURIComponent(this.title())
    return `https://covers.openlibrary.org/b/title/${q}-M.jpg`
  })

  imgFailed = signal(false)

  constructor() {
    effect(() => {
      this.imageUrl()
      this.imgFailed.set(false)
    })
  }

  onError() {
    this.imgFailed.set(true)
  }
}