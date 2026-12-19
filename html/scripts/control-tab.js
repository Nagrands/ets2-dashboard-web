'use strict';

const controlTab = document.createElement('button');
controlTab.id = 'control-tab';
controlTab.hidden = true;
document.body.append(controlTab);

function setControlsHidden(hidden) {
    document.documentElement.classList.toggle('controls-hidden', hidden);
    controlTab.setAttribute('aria-expanded', String(!hidden));
    controlTab.title = hidden ? tr('Показать управление', 'Show controls') : tr('Свернуть управление', 'Hide controls');
    controlTab.setAttribute('aria-label', controlTab.title);
    document.dispatchEvent(new Event('controlsvisibilitychange'));
}

setControlsHidden(DashboardPrefs.read('controlsHidden') === 'true');
controlTab.onclick = event => {
    event.stopPropagation();
    const hidden = !document.documentElement.classList.contains('controls-hidden');
    DashboardPrefs.save('controlsHidden', String(hidden));
    setControlsHidden(hidden);
};
window.addEventListener('storage', event => {
    if (event.key === 'ets2.controlsHidden') setControlsHidden(event.newValue === 'true');
});
