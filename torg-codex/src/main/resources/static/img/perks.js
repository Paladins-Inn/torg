function applyFilter() {
	let cosms = new Set();
	cosmFilters.forEach(e => {if(e.checked) cosms.add(e.dataset.value)});
	//perks.forEach(p => {})
	
	let groups = new Set();
	groupFilters.forEach(e => {if(e.checked) groups.add(e.dataset.value)});
	
	let powers = new Set();
	powerFilters.forEach(e => {if(e.checked) powers.add(e.dataset.value)});
	
	
	perks.forEach(p => {
		p.remove();
		if(groups.size > 0 && !groups.has(p.dataset.group)) {
			return;
		}
		if(powers.size > 0 && !powers.has(p.dataset.power)) {
			return;
		}
		if(cosms.size > 0 && !p.cosms.some(r=> cosms.has(r))) {
			return;
		}
		if(!raceFilter.options[raceFilter.selectedIndex].races.has(p.dataset.race)) {
			return;
		}
		
		visiblePerks.appendChild(p);
	});
}

let cosmFilters = Array.from(document.getElementsByClassName("filter-cosm")); 
let groupFilters = Array.from(document.getElementsByClassName("filter-group"));
let powerFilters = Array.from(document.getElementsByClassName("filter-power"))
let raceFilter = document.getElementById("filter-race");
Array.from(raceFilter.options).forEach(o=>o.races = new Set(JSON.parse(o.dataset.value)));
let perks = Array.from(document.getElementsByClassName("list-group-item-action"));
perks.forEach(e => e.cosms = JSON.parse(e.dataset.cosms));
let visiblePerks = document.getElementById("perk-list");

cosmFilters.forEach(e => e.onchange = applyFilter);
groupFilters.forEach(e => e.onchange = applyFilter);
powerFilters.forEach(e => e.onchange = applyFilter);
raceFilter.onchange = applyFilter;

window.addEventListener("pageshow", function(){
	applyFilter();
});