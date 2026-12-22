import { useEffect, useId, useRef, useState } from 'react'
import L from 'leaflet'
import { MapContainer, Marker, TileLayer, useMap, useMapEvents } from 'react-leaflet'
import markerIcon from 'leaflet/dist/images/marker-icon.png'
import markerIconRetina from 'leaflet/dist/images/marker-icon-2x.png'
import markerShadow from 'leaflet/dist/images/marker-shadow.png'
import 'leaflet/dist/leaflet.css'
import { Button } from './UI'

const DEFAULT_CENTER = [20.59, 78.96]
const DEFAULT_ZOOM = 5

L.Icon.Default.mergeOptions({
  iconRetinaUrl: markerIconRetina,
  iconUrl: markerIcon,
  shadowUrl: markerShadow,
})

function validCoordinate(value, min, max) {
  if (value === '' || value == null) return true
  const numeric = Number(value)
  return Number.isFinite(numeric) && numeric >= min && numeric <= max
}

function getPosition(value) {
  if (!value || value.latitude === '' || value.longitude === ''
    || value.latitude == null || value.longitude == null) return null
  const latitude = Number(value.latitude)
  const longitude = Number(value.longitude)
  if (!validCoordinate(latitude, -90, 90) || !validCoordinate(longitude, -180, 180)) return null
  return [latitude, longitude]
}

function MapSizeHandler({ position }) {
  const map = useMap()
  useEffect(() => {
    if (position) map.flyTo(position, 13)
    else map.flyTo(DEFAULT_CENTER, DEFAULT_ZOOM)
  }, [map, position?.[0], position?.[1]])

  useEffect(() => {
    const container = map.getContainer()
    const resizeObserver = typeof ResizeObserver === 'undefined'
      ? null
      : new ResizeObserver(() => map.invalidateSize())
    resizeObserver?.observe(container)
    const timeout = window.setTimeout(() => map.invalidateSize(), 0)
    return () => {
      resizeObserver?.disconnect()
      window.clearTimeout(timeout)
    }
  }, [map])

  return null
}

function MapClickHandler({ onChange, disabled }) {
  useMapEvents({
    click(event) {
      if (!disabled) onChange({ latitude: event.latlng.lat, longitude: event.latlng.lng })
    },
  })
  return null
}

function SearchResult(feature) {
  const properties = feature.properties || {}
  const label = [properties.name, properties.city, properties.state, properties.country]
    .filter((part, index, parts) => part && parts.indexOf(part) === index)
    .join(', ')
  const [longitude, latitude] = feature.geometry.coordinates
  return {
    label: label || 'Unnamed location',
    latitude,
    longitude,
  }
}

export default function LocationPicker({ value, onChange, label = 'Search for a location', disabled = false }) {
  const generatedId = useId().replace(/:/g, '')
  const searchId = `location-search-${generatedId}`
  const resultId = `location-results-${generatedId}`
  const [query, setQuery] = useState('')
  const [results, setResults] = useState([])
  const [activeIndex, setActiveIndex] = useState(-1)
  const [searchError, setSearchError] = useState('')
  const [locationError, setLocationError] = useState('')
  const [isSearching, setIsSearching] = useState(false)
  const skipSearch = useRef(false)
  const position = getPosition(value)
  const latitude = value?.latitude == null ? '' : String(value.latitude)
  const longitude = value?.longitude == null ? '' : String(value.longitude)
  const latitudeInvalid = !validCoordinate(latitude, -90, 90)
  const longitudeInvalid = !validCoordinate(longitude, -180, 180)

  useEffect(() => {
    if (skipSearch.current) {
      skipSearch.current = false
      return undefined
    }
    const searchTerm = query.trim()
    setActiveIndex(-1)
    setResults([])
    setSearchError('')
    setIsSearching(false)
    if (searchTerm.length < 3 || disabled) {
      setResults([])
      setIsSearching(false)
      return undefined
    }

    let controller
    const timeout = window.setTimeout(async () => {
      controller = new AbortController()
      setIsSearching(true)
      try {
        const response = await fetch(
          `https://photon.komoot.io/api/?q=${encodeURIComponent(searchTerm)}&limit=5&lang=en`,
          { signal: controller.signal },
        )
        if (!response.ok) throw new Error('Location search failed')
        const data = await response.json()
        setResults((data.features || []).slice(0, 5).map(SearchResult))
      } catch (error) {
        if (!controller.signal.aborted && error.name !== 'AbortError') {
          setResults([])
          setSearchError("Location search isn't available right now. You can enter coordinates manually.")
        }
      } finally {
        if (!controller.signal.aborted) setIsSearching(false)
      }
    }, 600)

    return () => {
      window.clearTimeout(timeout)
      controller?.abort()
    }
  }, [query, disabled])

  const chooseResult = (result) => {
    if (disabled) return
    onChange({ latitude: result.latitude, longitude: result.longitude })
    if (result.label !== query) {
      skipSearch.current = true
      setQuery(result.label)
    }
    setResults([])
    setActiveIndex(-1)
    setSearchError('')
    setLocationError('')
  }

  const updateManualCoordinate = (key, nextValue) => {
    if (disabled) return
    onChange({
      latitude: key === 'latitude' ? nextValue : latitude,
      longitude: key === 'longitude' ? nextValue : longitude,
    })
  }

  const useCurrentLocation = () => {
    if (disabled) return
    setLocationError('')
    if (!navigator.geolocation) {
      setLocationError('Location is unsupported in this browser. Enter coordinates manually.')
      return
    }
    navigator.geolocation.getCurrentPosition(({ coords }) => {
      onChange({ latitude: coords.latitude, longitude: coords.longitude })
      setLocationError('')
    }, (failure) => {
      setLocationError(failure.code === 1
        ? 'Location permission was denied. Enter coordinates manually or allow access in browser settings.'
        : 'Could not determine your location. Enter coordinates manually or try again.')
    }, { timeout: 10000, maximumAge: 60000 })
  }

  const clearLocation = () => {
    if (disabled) return
    onChange(null)
    setQuery('')
    setResults([])
    setSearchError('')
    setLocationError('')
  }

  const onSearchKeyDown = (event) => {
    if (event.key === 'ArrowDown' && results.length) {
      event.preventDefault()
      setActiveIndex((current) => (current + 1) % results.length)
    } else if (event.key === 'ArrowUp' && results.length) {
      event.preventDefault()
      setActiveIndex((current) => (current <= 0 ? results.length - 1 : current - 1))
    } else if (event.key === 'Enter' && activeIndex >= 0) {
      event.preventDefault()
      chooseResult(results[activeIndex])
    } else if (event.key === 'Escape') {
      setResults([])
      setActiveIndex(-1)
    }
  }

  return (
    <div className="location-picker">
      <div className="location-picker-search">
        <label htmlFor={searchId}>{label}</label>
        <input
          id={searchId}
          type="search"
          role="combobox"
          aria-autocomplete="list"
          aria-expanded={results.length > 0}
          aria-controls={resultId}
          aria-activedescendant={activeIndex >= 0 ? `${resultId}-${activeIndex}` : undefined}
          value={query}
          disabled={disabled}
          onChange={(event) => setQuery(event.target.value)}
          onKeyDown={onSearchKeyDown}
          placeholder="Search a place or address"
        />
        {results.length > 0 && <ul id={resultId} className="location-picker-results" role="listbox">
          {results.map((result, index) => <li
            id={`${resultId}-${index}`}
            key={`${result.latitude}-${result.longitude}-${result.label}`}
            role="option"
            aria-selected={index === activeIndex}
            onMouseDown={(event) => event.preventDefault()}
            onClick={() => chooseResult(result)}
          >{result.label}</li>)}
        </ul>}
        {isSearching && <small className="field-hint" role="status">Searching locations…</small>}
        {searchError && <small className="field-error" role="alert">{searchError}</small>}
      </div>

      <div className="location-picker-actions">
        <Button type="button" variant="outline" disabled={disabled} onClick={useCurrentLocation}>
          Use my current location
        </Button>
      </div>
      {locationError && <p className="field-error" role="status">{locationError}</p>}

      <div className="location-picker-map" aria-label="Map for choosing a location">
        <MapContainer
          center={position || DEFAULT_CENTER}
          zoom={position ? 13 : DEFAULT_ZOOM}
          scrollWheelZoom={!disabled}
          dragging={!disabled}
          className="location-picker-leaflet"
        >
          <TileLayer
            url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
            attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
          />
          <MapSizeHandler position={position} />
          <MapClickHandler onChange={onChange} disabled={disabled} />
          {position && <Marker
            position={position}
            draggable={!disabled}
            eventHandlers={{
              dragend(event) {
                if (!disabled) {
                  const point = event.target.getLatLng()
                  onChange({ latitude: point.lat, longitude: point.lng })
                }
              },
            }}
          />}
        </MapContainer>
      </div>

      <div className="location-picker-coordinates">
        <p aria-live="polite">
          {position
            ? `Coordinates: ${position[0].toFixed(5)}, ${position[1].toFixed(5)}`
            : 'Coordinates: no location selected'}
        </p>
        <Button type="button" variant="subtle" disabled={disabled} onClick={clearLocation}>Clear location</Button>
      </div>
      <div className="location-picker-manual">
        <div className="form-field">
          <label htmlFor={`latitude-${generatedId}`}>Latitude</label>
          <input
            id={`latitude-${generatedId}`}
            type="number"
            min="-90"
            max="90"
            step="any"
            value={latitude}
            disabled={disabled}
            aria-invalid={latitudeInvalid}
            onChange={(event) => updateManualCoordinate('latitude', event.target.value)}
          />
          {latitudeInvalid && <small className="field-error">Latitude must be between -90 and 90.</small>}
        </div>
        <div className="form-field">
          <label htmlFor={`longitude-${generatedId}`}>Longitude</label>
          <input
            id={`longitude-${generatedId}`}
            type="number"
            min="-180"
            max="180"
            step="any"
            value={longitude}
            disabled={disabled}
            aria-invalid={longitudeInvalid}
            onChange={(event) => updateManualCoordinate('longitude', event.target.value)}
          />
          {longitudeInvalid && <small className="field-error">Longitude must be between -180 and 180.</small>}
        </div>
      </div>
    </div>
  )
}
