import { useState, useEffect, useCallback } from 'react'
import { X, ChevronLeft, ChevronRight, ZoomIn } from 'lucide-react'
import SectionHeading from '../components/SectionHeading.jsx'
import { getGallery } from '../services/galleryService.js'
import { mediaUrl } from '../lib/api.js'
import { GALLERY } from '../data/site'

export default function Gallery() {
  const [images, setImages] = useState([])
  const [index, setIndex] = useState(null)
  const open = index !== null

  useEffect(() => {
    let active = true
    getGallery()
      .then((data) => {
        if (!active) return
        const items = Array.isArray(data) && data.length
          ? data.map((g) => ({ src: mediaUrl(g.mediaId), caption: g.caption }))
          : GALLERY.map((src) => ({ src, caption: null }))
        setImages(items)
      })
      .catch(() => {
        if (active) setImages(GALLERY.map((src) => ({ src, caption: null })))
      })
    return () => {
      active = false
    }
  }, [])

  const close = useCallback(() => setIndex(null), [])
  const prev = useCallback(() => setIndex((i) => (i === 0 ? images.length - 1 : i - 1)), [images.length])
  const next = useCallback(() => setIndex((i) => (i === images.length - 1 ? 0 : i + 1)), [images.length])

  useEffect(() => {
    if (!open) return
    const onKey = (e) => {
      if (e.key === 'Escape') close()
      if (e.key === 'ArrowLeft') prev()
      if (e.key === 'ArrowRight') next()
    }
    document.body.style.overflow = 'hidden'
    window.addEventListener('keydown', onKey)
    return () => {
      document.body.style.overflow = ''
      window.removeEventListener('keydown', onKey)
    }
  }, [open, close, prev, next])

  return (
    <div className="pt-28 section-pad">
      <div className="container-max">
        <SectionHeading
          eyebrow="Gallery"
          title="Inside MA Turf Park"
          subtitle="A glimpse of our world-class arenas, floodlit nights, and the players who own the pitch."
        />

        {/* Masonry via CSS columns */}
        <div className="columns-1 sm:columns-2 lg:columns-3 gap-5 [column-fill:_balance]">
          {images.map((img, i) => (
            <button
              key={img.src + i}
              onClick={() => setIndex(i)}
              className="group relative mb-5 block w-full overflow-hidden rounded-2xl break-inside-avoid focus:outline-none focus:ring-2 focus:ring-royal-500"
            >
              <img
                src={img.src}
                alt={img.caption || `Gallery ${i + 1}`}
                className="w-full object-cover transition-transform duration-700 group-hover:scale-110"
                style={{ aspectRatio: i % 3 === 0 ? '4 / 5' : i % 3 === 1 ? '4 / 3' : '1 / 1' }}
              />
              <span className="absolute inset-0 bg-navy-900/0 group-hover:bg-navy-900/40 transition-colors duration-300" />
              <span className="absolute inset-0 grid place-items-center opacity-0 group-hover:opacity-100 transition-opacity duration-300">
                <span className="grid h-12 w-12 place-items-center rounded-full bg-white/90 text-royal-700 shadow-neon">
                  <ZoomIn className="h-6 w-6" />
                </span>
              </span>
              {img.caption && (
                <span className="absolute inset-x-0 bottom-0 bg-gradient-to-t from-navy-950/80 to-transparent p-3 text-left text-xs font-medium text-white opacity-0 transition-opacity duration-300 group-hover:opacity-100">
                  {img.caption}
                </span>
              )}
            </button>
          ))}
        </div>
      </div>

      {/* Lightbox */}
      {open && images[index] && (
        <div
          className="fixed inset-0 z-[70] grid place-items-center bg-navy-950/90 backdrop-blur-sm p-4 animate-fadeIn"
          onClick={close}
        >
          <button
            onClick={close}
            className="absolute top-5 right-5 h-11 w-11 grid place-items-center rounded-full bg-white/10 text-white hover:bg-white/20"
            aria-label="Close"
          >
            <X className="h-6 w-6" />
          </button>
          <button
            onClick={(e) => {
              e.stopPropagation()
              prev()
            }}
            className="absolute left-4 sm:left-8 h-12 w-12 grid place-items-center rounded-full bg-white/10 text-white hover:bg-white/20"
            aria-label="Previous"
          >
            <ChevronLeft className="h-7 w-7" />
          </button>
          <img
            src={images[index].src}
            alt={images[index].caption || `Gallery ${index + 1}`}
            onClick={(e) => e.stopPropagation()}
            className="max-h-[82vh] max-w-[92vw] rounded-2xl object-contain shadow-2xl animate-fadeUp"
          />
          <button
            onClick={(e) => {
              e.stopPropagation()
              next()
            }}
            className="absolute right-4 sm:right-8 h-12 w-12 grid place-items-center rounded-full bg-white/10 text-white hover:bg-white/20"
            aria-label="Next"
          >
            <ChevronRight className="h-7 w-7" />
          </button>
          <span className="absolute bottom-6 left-1/2 -translate-x-1/2 text-white/80 text-sm">
            {index + 1} / {images.length}
          </span>
        </div>
      )}
    </div>
  )
}
