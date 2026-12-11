autocomplete('#search-input', { hint: false }, [{
	source: function(query, cb) {
		query = query.trim();
		if(query.length<3) {
			cb([]);
			return;
		}
		let url = new URL('/search', document.baseURI);
		url.searchParams.append('q', query);
		fetch(url)
			.then(response => response.json())
			.then(cb)
			.catch((error) => {
				console.error('Error:', error);
				cb([]);
			});
	},
	displayKey: 'my_attribute',
	templates: {
		suggestion: function(suggestion) {
			return suggestion.name+'<span class="search-secondary">»'+suggestion.type+'</span>';
		}
	}
}])
.on('autocomplete:selected', function(event, suggestion, dataset, context) {
	window.location.href = suggestion.link;
});