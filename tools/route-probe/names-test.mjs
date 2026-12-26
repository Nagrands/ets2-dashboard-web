import assert from 'node:assert/strict';
import {gameNames} from './names.mjs';

const files={
    'def/city/berlin.sii':'city_data : city.berlin { city_name: "Berlin" city_name_localized: "@@city_berlin@@" }',
    'def/company/cargo.sii':'company_permanent : company.permanent.cargo { name: "@@company_cargo@@" }',
    'locale/ru_ru/local.sii':'key[]: "city_berlin"\nkey[]: "company_cargo"\nval[]: "Берлин"\nval[]: "Груз"',
    'locale/en_gb/local.sui':'key[0]: "company_cargo"\nval[0]: "Cargo"'
};
const names=gameNames([{has:()=>true,list:dir=>Object.keys(files).filter(f=>f.startsWith(dir+'/')).map(f=>f.split('/').pop()),
    read:f=>Buffer.from(files[f])}]);
assert.deepEqual(JSON.parse(JSON.stringify(names)),{
    cities:{berlin:{original:'Berlin',ru:'Берлин'}},companies:{cargo:{ru:'Груз',en:'Cargo'}}
});
console.log('Route names OK');
