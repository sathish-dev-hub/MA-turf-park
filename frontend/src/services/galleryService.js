import { apiFetch } from '../lib/api.js'

// Public gallery: active manual images + published event (GALLERY) images.
export const getGallery = () => apiFetch('/gallery')
