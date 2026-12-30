// The API and GeoJSON use longitude/latitude (EPSG:4326); the map itself is drawn in
// Web Mercator (EPSG:3857), like the background tiles. OpenLayers converts between them.
const API_PROJECTION = 'EPSG:4326';
const MAP_PROJECTION = 'EPSG:3857';
const geoJson = new ol.format.GeoJSON({dataProjection: API_PROJECTION, featureProjection: MAP_PROJECTION});

const $ = id => document.getElementById(id);
let token = null; // kept in memory only, so closing the page signs you out

// --- Layers -----------------------------------------------------------------

const text = (value, offsetY = 0, color = '#fff') => new ol.style.Text({
    text: value, offsetY, font: '600 13px system-ui, sans-serif',
    fill: new ol.style.Fill({color}),
    stroke: offsetY ? new ol.style.Stroke({color: '#fff', width: 3}) : undefined
});

const departments = new ol.source.Vector();
const students = new ol.source.Vector();
const area = new ol.source.Vector();

const areaLayer = new ol.layer.Vector({
    source: area,
    style: new ol.style.Style({
        fill: new ol.style.Fill({color: 'rgba(180, 83, 9, 0.12)'}),
        stroke: new ol.style.Stroke({color: '#b45309', width: 2})
    })
});

// Students from the same town share a point, so they are shown as one circle with a count.
const studentLayer = new ol.layer.Vector({
    source: new ol.source.Cluster({source: students, distance: 35}),
    style: cluster => {
        const count = cluster.get('features').length;
        return new ol.style.Style({
            image: new ol.style.Circle({
                radius: 11 + Math.min(count, 12),
                fill: new ol.style.Fill({color: '#0f766e'}),
                stroke: new ol.style.Stroke({color: '#fff', width: 2})
            }),
            text: text(String(count))
        });
    }
});

const departmentLayer = new ol.layer.Vector({
    source: departments,
    style: feature => new ol.style.Style({
        image: new ol.style.RegularShape({
            points: 4, radius: 11, angle: 0,
            fill: new ol.style.Fill({color: '#b45309'}),
            stroke: new ol.style.Stroke({color: '#fff', width: 2})
        }),
        text: text(feature.get('code'), -20, '#7c2d12')
    })
});

const popup = new ol.Overlay({
    element: $('popup'), positioning: 'bottom-center', offset: [0, -16],
    autoPan: {animation: {duration: 200}} // keeps the whole popup visible on small screens
});

const map = new ol.Map({
    target: 'map',
    layers: [new ol.layer.Tile({source: new ol.source.OSM()}), areaLayer, studentLayer, departmentLayer],
    overlays: [popup],
    view: new ol.View({center: ol.proj.fromLonLat([20.8, 44.2]), zoom: 7})
});

// --- API --------------------------------------------------------------------

async function api(path, body) {
    const response = await fetch(path, {
        method: body ? 'POST' : 'GET',
        headers: {
            ...(body && {'Content-Type': 'application/json'}),
            ...(token && {Authorization: `Bearer ${token}`})
        },
        body: body && JSON.stringify(body)
    });
    if (response.status === 403) {
        throw new Error('Only admins can see where students live.');
    }
    const json = await response.json();
    if (!response.ok) {
        throw new Error(json.message);
    }
    return json.data;
}

// --- Showing results --------------------------------------------------------

function setStatus(message, isError = false) {
    $('status').textContent = message;
    $('status').classList.toggle('error', isError);
}

/** Runs one user action and shows its error instead of failing silently. */
async function run(action) {
    try {
        await action();
    } catch (error) {
        setStatus(error.message, true);
    }
}

function showStudents(collection, description) {
    popup.setPosition(undefined);
    students.clear();
    students.addFeatures(geoJson.readFeatures(collection));

    const count = collection.features.length;
    setStatus(`${count} ${count === 1 ? 'student' : 'students'} ${description}`);
    $('results').replaceChildren(...collection.features.map(({properties}) => {
        const item = document.createElement('li');
        const who = document.createElement('span');
        const where = document.createElement('small');
        const distance = document.createElement('span');
        who.textContent = properties.name;
        where.textContent = [properties.city, properties.department].filter(Boolean).join(' · ');
        distance.className = 'distance';
        distance.textContent = properties.distanceKm === null ? '–' : `${properties.distanceKm} km`;
        who.append(where);
        item.append(who, distance);
        return item;
    }));
}

async function showAll() {
    const collection = await api('/api/map/students');
    stopDrawing();
    area.clear();
    showStudents(collection, 'with a known home town');
}

// --- Actions ----------------------------------------------------------------

$('login').addEventListener('submit', event => {
    event.preventDefault();
    const {email, password} = event.target.elements;
    run(async () => {
        token = null;
        token = (await api('/auth/login', {email: email.value, password: password.value})).accessToken;
        password.value = '';

        const collection = await api('/api/map/departments');
        departments.clear();
        departments.addFeatures(geoJson.readFeatures(collection));
        $('near').elements.departmentId.replaceChildren(
            ...collection.features.map(({id, properties}) => new Option(properties.name, id)));

        await showAll();
        $('login').hidden = true;
        $('tools').hidden = false;
    });
});

$('near').addEventListener('submit', event => {
    event.preventDefault();
    const {departmentId, radiusKm} = event.target.elements;
    run(async () => {
        const collection = await api(`/api/map/students/near?departmentId=${departmentId.value}&radiusKm=${radiusKm.value}`);
        stopDrawing();
        area.clear();

        // A circle on the globe, not on the flat map: Mercator would draw it too small this far north.
        const center = ol.proj.toLonLat(departments.getFeatureById(departmentId.value).getGeometry().getCoordinates());
        const circle = ol.geom.Polygon.circular(center, radiusKm.value * 1000, 96).transform(API_PROJECTION, MAP_PROJECTION);
        area.addFeature(new ol.Feature(circle));
        map.getView().fit(circle, {padding: [40, 40, 40, 40], duration: 300});

        showStudents(collection, `within ${radiusKm.value} km`);
    });
});

let drawing = null;

function stopDrawing() {
    if (drawing) {
        map.removeInteraction(drawing);
        drawing = null;
    }
    $('draw').setAttribute('aria-pressed', 'false');
}

$('draw').addEventListener('click', () => {
    if (drawing) {
        stopDrawing();
        return;
    }
    area.clear();
    popup.setPosition(undefined);
    drawing = new ol.interaction.Draw({source: area, type: 'Polygon'});
    drawing.on('drawend', ({feature}) => {
        // Removed after this event, so the closing double click does not also zoom the map.
        setTimeout(stopDrawing, 300);
        run(async () => {
            const polygon = geoJson.writeGeometryObject(feature.getGeometry());
            showStudents(await api('/api/map/students/in-area', polygon), 'in the drawn area');
        });
    });
    map.addInteraction(drawing);
    $('draw').setAttribute('aria-pressed', 'true');
    setStatus('Click to add corners, double-click to finish.');
});

$('reset').addEventListener('click', () => run(showAll));

map.on('click', event => {
    if (drawing) {
        return;
    }
    const feature = map.forEachFeatureAtPixel(event.pixel, f => f, {layerFilter: layer => layer !== areaLayer});
    popup.setPosition(undefined);
    if (!feature) {
        return;
    }
    const members = feature.get('features');
    $('popup').textContent = members
        ? members.slice(0, 8).map(s => `${s.get('name')} (${s.get('city')})`).join('\n')
            + (members.length > 8 ? `\nand ${members.length - 8} more` : '')
        : feature.get('name');
    $('popup').hidden = false;
    popup.setPosition(feature.getGeometry().getCoordinates());
});
