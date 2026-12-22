package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.AppRoute
import com.example.data.SortOption

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    state: StoreUiState,
    viewModel: StoreViewModel,
    onVoiceSearchClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showFilterSheet by remember { mutableStateOf(false) }
    val results = remember(state.products, state.searchQuery, state.filterState) {
        viewModel.filteredProducts(state.products, state.searchQuery)
    }
    val hasActiveFilter = state.searchQuery.isNotBlank() ||
        state.filterState.category.isNotBlank() ||
        state.filterState.brand.isNotBlank() ||
        state.filterState.inStockOnly ||
        state.filterState.sort != SortOption.RELEVANCE

    val activeFilterCount = listOf(
        state.filterState.category.isNotBlank(),
        state.filterState.brand.isNotBlank(),
        state.filterState.inStockOnly,
        state.filterState.sort != SortOption.RELEVANCE
    ).count { it }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Search Input Header
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("search_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = { viewModel.updateSearchQuery(it) },
                    placeholder = { Text("Search SelaiBazar…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { viewModel.commitSearch(state.searchQuery) }),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                            IconButton(
                                onClick = onVoiceSearchClick,
                                modifier = Modifier.testTag("search_voice_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Mic,
                                    contentDescription = "Voice search",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_text_input")
                )
                IconButton(
                    onClick = { showFilterSheet = true },
                    modifier = Modifier.testTag("search_filter_button")
                ) {
                    Icon(
                        Icons.Rounded.FilterList,
                        contentDescription = "Filter results",
                        tint = if (activeFilterCount > 0) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Quick Sort / Active Filter Chips Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = activeFilterCount > 0,
                    onClick = { showFilterSheet = true },
                    label = { Text(if (activeFilterCount > 0) "Filters ($activeFilterCount)" else "Filters") },
                    leadingIcon = { Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            items(SortOption.entries) { option ->
                FilterChip(
                    selected = state.filterState.sort == option,
                    onClick = { viewModel.updateFilter { it.copy(sort = option) } },
                    label = { Text(option.label) }
                )
            }
            if (hasActiveFilter) {
                item {
                    TextButton(onClick = {
                        viewModel.updateSearchQuery("")
                        viewModel.resetFilters()
                    }) {
                        Text("Reset")
                    }
                }
            }
        }

        if (!hasActiveFilter) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Recent Searches
                if (state.searchHistory.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Recent Searches", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { viewModel.clearSearchHistory() }) {
                                Text("Clear")
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.searchHistory.forEach { term ->
                                Surface(
                                    modifier = Modifier
                                        .height(40.dp)
                                        .clickable { viewModel.commitSearch(term) },
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text(term, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }

                // Recommended Categories
                if (state.categories.isNotEmpty()) {
                    item {
                        Text("Popular Categories", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.categories.take(10).forEach { cat ->
                                FilterChip(
                                    selected = false,
                                    onClick = { viewModel.updateFilter { it.copy(category = cat) } },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }
                }

                // Continue Shopping (Recently Viewed)
                val recentProducts = state.recentViewedIds.mapNotNull { id ->
                    state.products.firstOrNull { it.id == id }
                }
                if (recentProducts.isNotEmpty()) {
                    item {
                        Text("Continue Shopping", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(recentProducts.take(8), key = { "rc_${it.id}" }) { p ->
                                ProductCard(
                                    product = p,
                                    isWishlisted = p.id in state.wishlist,
                                    onProductClick = { viewModel.navigate(AppRoute.ProductDetail(p.id)) },
                                    onWishlistClick = { viewModel.toggleWishlist(p.id) },
                                    modifier = Modifier.width(156.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (results.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.Search,
                    title = "No matching products",
                    subtitle = "Try a shorter keyword or remove active filters.",
                    actionLabel = "Clear Filters",
                    onAction = {
                        viewModel.updateSearchQuery("")
                        viewModel.resetFilters()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = "${results.size} result(s) found",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    contentPadding = PaddingValues(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(results, key = { it.id }) { p ->
                        ProductCard(
                            product = p,
                            isWishlisted = p.id in state.wishlist,
                            onProductClick = {
                                if (state.searchQuery.isNotBlank()) viewModel.commitSearch(state.searchQuery)
                                viewModel.navigate(AppRoute.ProductDetail(p.id))
                            },
                            onWishlistClick = { viewModel.toggleWishlist(p.id) },
                            onQuickAdd = {
                                viewModel.addToCart(
                                    p,
                                    p.colors.firstOrNull()?.name.orEmpty(),
                                    p.sizes.firstOrNull().orEmpty(),
                                    p.minQty
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Filter & Sort", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

                Text("Category", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.filterState.category.isBlank(),
                        onClick = { viewModel.updateFilter { it.copy(category = "") } },
                        label = { Text("All") }
                    )
                    state.categories.take(12).forEach { cat ->
                        FilterChip(
                            selected = state.filterState.category.equals(cat, true),
                            onClick = { viewModel.updateFilter { it.copy(category = cat) } },
                            label = { Text(cat) }
                        )
                    }
                }

                Text("Brand", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.filterState.brand.isBlank(),
                        onClick = { viewModel.updateFilter { it.copy(brand = "") } },
                        label = { Text("All") }
                    )
                    state.brands.take(10).forEach { br ->
                        FilterChip(
                            selected = state.filterState.brand.equals(br, true),
                            onClick = { viewModel.updateFilter { it.copy(brand = br) } },
                            label = { Text(br) }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable {
                        viewModel.updateFilter { it.copy(inStockOnly = !it.inStockOnly) }
                    }
                ) {
                    Checkbox(
                        checked = state.filterState.inStockOnly,
                        onCheckedChange = { checked -> viewModel.updateFilter { it.copy(inStockOnly = checked) } }
                    )
                    Text("Show In-Stock items only", style = MaterialTheme.typography.bodyMedium)
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.resetFilters()
                            showFilterSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Clear All") }
                    Button(
                        onClick = { showFilterSheet = false },
                        modifier = Modifier.weight(1f)
                    ) { Text("Apply (${results.size})") }
                }
            }
        }
    }
}
