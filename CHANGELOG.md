# Changelog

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
