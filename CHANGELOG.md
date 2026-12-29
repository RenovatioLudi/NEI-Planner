# Changelog

## 0.1.4
- A new card takes the item you looked up, on recipes that accept several items.
- Undo and redo keys can be changed in the planner's settings, under Controls.
- Ctrl+Alt+Z no longer undoes.
- The settings have Item columns, which sets the room left for JEI's or NEI's item list.
- The number pop-up takes functions such as sqrt and max, and a % for hundredths. As in ModularUI, X now means
  exa and E is Euler's number.
- The tour is no longer listed in the menu or the settings.

## 0.1.3
- Botania has mana cards for the Endoflame, Hydroangeas, Thermalily, Gourmaryllis, Kekimurus, Munchdew and
  Entropinnyum, under the toolbar's bolt key.
- The Fluid Tank card empties and fills Tech Reborn's cells.
- The Fluid Tank card has a picture, so it is no longer a blank box when zoomed out.
- Create's Recipe Sequence, Manual Item Application and Mysterious Item Conversion cards show a block instead of an empty box.
- Where a recipe takes any item of a tag, a new card picks that mod's own, such as Create's Golden Sheet.
- Fit keeps the drawers and names at the ends of the board on screen.
- A placed card keeps its name when you see it from far away.
- The minimap shows a count on small cards, and its "Changed" note wraps instead of running off the screen.
- Occultism's spirit cards are named for the spirit, such as "Foliot Crusher".
- A card whose recipe takes no time reads "instant" in place of a tiny count.
- The power key reads the plan's own unit, such as FE/t, when no card uses EU.
- The overview no longer lists tiny leftovers from rounding.
- The bolt key's tip no longer covers the picker's search box.

## 0.1.2
- Recipes on one shared machine can be wired to each other again by dragging.
- Ctrl with a selection box takes picked cards out of the selection again.
- A middle click on a card's amps opens the amps box again.
- A pasted shared machine is one card again. Before, its recipes landed on top of each other.
- One damaged plan in the save file no longer stops every plan from loading.
- Create sequenced assembly on Fabric counts fluid for every loop.
- Large plan pictures can be imported from their pixels again.
- Keys bound to a mouse side button work on 26.3.
- Escape while placing a card no longer flashes the pause menu on Fabric 26.2 and newer.
- R and U over a fluid in the side panel open the planner's own lookup again.
- The recipe viewer's bookmark key works over ports and drawers as well as the side panel.

## 0.1.1
- With NEI Rewrite 1.5.1 or newer, NEI's recipe window now stays visible behind the planner's menu overlay instead of vanishing.
- Improved NEI and JEI integration: vanilla recipe category titles, fluid/chemical recipe decoding, item zoom suppression while hovering planner cards, and typing focus handling on 26.1.2+.
- Hardened plan saving and loading: per-file save and backup queueing, size and image-export bounds, corrupted-entry recovery, and world-leave state resets.
- Fixed canvas interactions (Ctrl+X, copy/paste, middle-click AMPS, selection box and drag cancellation, shared-machine drop guard) and world overlay cleanup across dimension changes.
- Improved recipe reading and math for GregTech CEu Modern, HBM's Nuclear Tech Mod, Tech Reborn, Modern Industrialization, Create, and Fabric droplet precision.

## 0.1.0
- First version.
- Cards read recipe times, power and output chances from HBM's Nuclear Tech Mod, GregTech CEu Modern, Tech Reborn,
  Modern Industrialization, Immersive Engineering, Mekanism, Create, Botania, Ars Nouveau, Occultism and Theurgy.
- The power key also shows FE/t and AE/t.
- With NEI Rewrite 1.4.2 or older there is no planner button on NEI's bar or on recipe pages, favourite items don't pick
  a new card's ingredients, and in cheat mode a click on the item list gives the item. Press F8 to open the planner and
  use + on a recipe page. NEI Rewrite 1.5.0 or newer has all of these.
