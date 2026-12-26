import { CircleMarker, MapContainer, Popup, TileLayer } from 'react-leaflet';
import 'leaflet/dist/leaflet.css';

const DEFAULT_TILE_URL = 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png';
const DEFAULT_ATTRIBUTION = '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors';

export default function LocationMap({ name, latitude, longitude, coordinateSourceUrl }: {
  name: string;
  latitude: number | null;
  longitude: number | null;
  coordinateSourceUrl: string | null;
}) {
  if (latitude == null || longitude == null) {
    return <div className="location-map location-map--missing"><span aria-hidden="true">⌖</span><h3>Map location awaiting verification</h3><p>Coordinates are not published until a source can confirm the destination pin.</p></div>;
  }
  const tileUrl = import.meta.env.VITE_MAP_TILE_URL || DEFAULT_TILE_URL;
  const attribution = import.meta.env.VITE_MAP_TILE_ATTRIBUTION || DEFAULT_ATTRIBUTION;
  const directions = `https://www.google.com/maps/dir/?api=1&destination=${latitude},${longitude}`;
  return <div className="location-map-wrap">
    <MapContainer className="location-map" center={[latitude, longitude]} zoom={13} scrollWheelZoom zoomControl>
      <TileLayer attribution={attribution} url={tileUrl} />
      <CircleMarker center={[latitude, longitude]} radius={10} pathOptions={{ color: '#fffefa', weight: 3, fillColor: '#c36a58', fillOpacity: 1 }}>
        <Popup>{name}</Popup>
      </CircleMarker>
    </MapContainer>
    <div className="location-map__footer"><span>{latitude.toFixed(6)}, {longitude.toFixed(6)}{coordinateSourceUrl && <> · <a href={coordinateSourceUrl} target="_blank" rel="noreferrer">Coordinate source</a></>}</span><a className="inline-link" href={directions} target="_blank" rel="noreferrer">Directions in Google Maps ↗</a></div>
  </div>;
}
