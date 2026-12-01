package com.fiesta.guardfixture;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.inventory.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.plugin.java.JavaPlugin;
import fr.xephi.authme.api.v3.AuthMeApi;
public final class GuardFixture extends JavaPlugin implements Listener {
 private final Set<UUID> authenticated=new HashSet<>();private final String fixturePassword="FixturePass"+UUID.randomUUID().toString().substring(0,3)+"!";private boolean started=false;private java.lang.reflect.Field luckField;private Object originalLuck;
 private void check(boolean value,String why){if(!value)throw new AssertionError(why);}
 private void checkEmptyTrustMenu(Player p){
  Bukkit.dispatchCommand(p,"trust gui");Inventory menu=p.getOpenInventory().getTopInventory();
  check(menu.getHolder().getClass().getName().contains("TrustMenu"),"builder opens helper list");
  check(menu.getItem(22)!=null&&menu.getItem(22).getType()==Material.PAPER,"empty helper list shows an empty-state item");
  check(menu.getItem(22).getItemMeta().getDisplayName().contains("No helpers on this list"),"empty helper list explains its state");
  check(menu.getItem(22).getItemMeta().getLore().stream().anyMatch(line->line.contains("green dye")),"empty helper list points to the add control");
  check(menu.getItem(47)!=null&&menu.getItem(47).getType()==Material.BOOK,"empty helper list shows its guide");
  check(menu.getItem(49)!=null&&menu.getItem(49).getType()==Material.LIME_DYE,"empty helper list shows the add control");
  checkEmptyAddMenu(p);
 }
 @SuppressWarnings("unchecked") private void checkEmptyAddMenu(Player p){
  try{
   JavaPlugin guard=(JavaPlugin)Bukkit.getPluginManager().getPlugin("FiestaSpawnGuard");
   java.lang.reflect.Field field=guard.getClass().getDeclaredField("grants");field.setAccessible(true);
   Map<UUID,Set<UUID>> grants=(Map<UUID,Set<UUID>>)field.get(guard);UUID owner=p.getUniqueId();Set<UUID> previous=grants.get(owner);
   Set<UUID> saved=previous==null?null:new HashSet<>(previous);Set<UUID> online=new HashSet<>();for(Player player:Bukkit.getOnlinePlayers())online.add(player.getUniqueId());grants.put(owner,online);
   try{
    java.lang.reflect.Method render=guard.getClass().getDeclaredMethod("showTrustMenu",Player.class,UUID.class,int.class,boolean.class,UUID.class);render.setAccessible(true);render.invoke(guard,p,owner,0,true,null);
    Inventory menu=p.getOpenInventory().getTopInventory();check(menu.getItem(22)!=null&&menu.getItem(22).getType()==Material.PAPER,"empty add page shows an empty-state item");
    check(menu.getItem(22).getItemMeta().getDisplayName().contains("No players to add"),"empty add page explains its state");
    check(menu.getItem(22).getItemMeta().getLore().stream().anyMatch(line->line.contains("arrow below")),"empty add page points back to the helper list");
    check(menu.getItem(49)!=null&&menu.getItem(49).getType()==Material.ARROW,"empty add page has a back control");
   }finally{if(saved==null)grants.remove(owner);else grants.put(owner,saved);}
  }catch(Throwable t){throw new AssertionError("empty add page fixture failed",t);}
 }
 public void onEnable(){Bukkit.getPluginManager().registerEvents(this,this);getLogger().info("GUARD_FIXTURE_READY");}
 @EventHandler public void join(PlayerJoinEvent e){Player p=e.getPlayer();Bukkit.getScheduler().runTaskLater(this,()->{
  try{AuthMeApi.getInstance().forceRegister(p,fixturePassword,true);Bukkit.getScheduler().runTaskLater(this,()->{
   if(!AuthMeApi.getInstance().isAuthenticated(p))AuthMeApi.getInstance().forceLogin(p);
   Bukkit.getScheduler().runTaskLater(this,()->{
    if(AuthMeApi.getInstance().isAuthenticated(p)){authenticated.add(p.getUniqueId());p.setGameMode(GameMode.CREATIVE);p.setInvulnerable(true);}
    if(!started&&authenticated.size()==3){started=true;Bukkit.getScheduler().runTaskLater(this,this::run,40L);}
   },40L);
  },80L);}catch(Throwable ex){fail(ex);}
 },20L);}
 private boolean breaking(Player p,Location l){BlockBreakEvent e=new BlockBreakEvent(l.getBlock(),p);Bukkit.getPluginManager().callEvent(e);return e.isCancelled();}
 private boolean insideSpawn(Location l){long x=l.getBlockX()>>4,z=l.getBlockZ()>>4;return x*x+z*z<=32L*32L;}
 private void doubleChestBoundary(Player visitor,World world){
  Block outside=world.getBlockAt(-513,70,0),inside=world.getBlockAt(-512,70,0);
  org.bukkit.block.data.type.Chest west=(org.bukkit.block.data.type.Chest)Bukkit.createBlockData(Material.CHEST),east=(org.bukkit.block.data.type.Chest)Bukkit.createBlockData(Material.CHEST);
  west.setFacing(org.bukkit.block.BlockFace.NORTH);west.setType(org.bukkit.block.data.type.Chest.Type.LEFT);east.setFacing(org.bukkit.block.BlockFace.NORTH);east.setType(org.bukkit.block.data.type.Chest.Type.RIGHT);
  outside.setBlockData(west,false);inside.setBlockData(east,false);
  Inventory inventory=((org.bukkit.block.Chest)inside.getState()).getInventory();check(inventory.getHolder() instanceof org.bukkit.block.DoubleChest,"boundary chests combine into a double chest");
  org.bukkit.block.DoubleChest chest=(org.bukkit.block.DoubleChest)inventory.getHolder();
  check(insideSpawn(((BlockState)chest.getLeftSide()).getLocation())!=insideSpawn(((BlockState)chest.getRightSide()).getLocation()),"double chest has one protected and one unprotected half");
  check(!insideSpawn(inventory.getLocation()),"combined double-chest location falls outside the protected circle");
  visitor.openInventory(inventory);check(!(visitor.getOpenInventory().getTopInventory().getHolder() instanceof org.bukkit.block.DoubleChest),"visitor cannot open a double chest straddling the protected boundary");visitor.closeInventory();outside.setType(Material.AIR);inside.setType(Material.AIR);
 }
 private int headSlot(Player p,String name){for(int i=0;i<45;i++){ItemStack item=p.getOpenInventory().getTopInventory().getItem(i);if(item!=null&&item.getType()==Material.PLAYER_HEAD&&item.getItemMeta().getDisplayName().contains(name))return i;}throw new AssertionError("Missing menu entry for "+name);}
 private void click(Player p,int slot){InventoryClickEvent e=new InventoryClickEvent(p.getOpenInventory(),InventoryType.SlotType.CONTAINER,slot,ClickType.LEFT,InventoryAction.PICKUP_ALL);Bukkit.getPluginManager().callEvent(e);check(e.isCancelled(),"GUI click cancelled");}
 private void run(){try{
  Player b=Bukkit.getPlayerExact("GuardBuilder"),f=Bukkit.getPlayerExact("GuardFriend"),v=Bukkit.getPlayerExact("GuardVisitor");
  check(b!=null&&f!=null&&v!=null,"fixture players online");World w=Bukkit.getWorld("world");Location in=new Location(w,16,70,16),out=new Location(w,1024,70,1024);
  check(breaking(b,in)&&breaking(f,in)&&breaking(v,in),"ordinary players blocked inside");
  check(!breaking(v,out),"outside protected area unaffected");
  PlayerInteractEvent interact=new PlayerInteractEvent(v,Action.RIGHT_CLICK_BLOCK,null,in.getBlock(),org.bukkit.block.BlockFace.UP);
  in.getBlock().setType(Material.CHEST);Bukkit.getPluginManager().callEvent(interact);
  check(interact.useInteractedBlock()==Event.Result.DENY,"visitor cannot open protected chest");
  doubleChestBoundary(v,w);
  in.getBlock().setType(Material.OAK_TRAPDOOR);PlayerInteractEvent door=new PlayerInteractEvent(v,Action.RIGHT_CLICK_BLOCK,new ItemStack(Material.BREAD),in.getBlock(),org.bukkit.block.BlockFace.UP);Bukkit.getPluginManager().callEvent(door);
  check(door.useInteractedBlock()!=Event.Result.DENY&&door.useItemInHand()!=Event.Result.DENY,"visitor can use trapdoor and eat");
  PlayerInteractEvent hoe=new PlayerInteractEvent(v,Action.RIGHT_CLICK_BLOCK,new ItemStack(Material.IRON_HOE),in.getBlock(),org.bukkit.block.BlockFace.UP);Bukkit.getPluginManager().callEvent(hoe);check(hoe.useItemInHand()==Event.Result.DENY,"visitor cannot modify protected block with hoe");
  InventoryClickEvent personal=new InventoryClickEvent(v.getOpenInventory(),InventoryType.SlotType.CONTAINER,0,ClickType.LEFT,InventoryAction.PICKUP_ALL);Bukkit.getPluginManager().callEvent(personal);check(!personal.isCancelled(),"visitor can use personal inventory");
  Entity zombie=w.spawnEntity(in,EntityType.ZOMBIE),cow=w.spawnEntity(in,EntityType.COW);
  EntityDamageByEntityEvent hostile=new EntityDamageByEntityEvent(v,zombie,DamageCause.ENTITY_ATTACK,1.0);Bukkit.getPluginManager().callEvent(hostile);check(!hostile.isCancelled(),"visitor can fight hostile mobs");
  EntityDamageByEntityEvent passive=new EntityDamageByEntityEvent(v,cow,DamageCause.ENTITY_ATTACK,1.0);Bukkit.getPluginManager().callEvent(passive);check(passive.isCancelled(),"visitor cannot damage protected animals");zombie.remove();cow.remove();
  Entity villager=w.spawnEntity(in,EntityType.VILLAGER),stand=w.spawnEntity(in,EntityType.ARMOR_STAND);
  org.bukkit.event.player.PlayerInteractEntityEvent trade=new org.bukkit.event.player.PlayerInteractEntityEvent(v,villager);Bukkit.getPluginManager().callEvent(trade);check(!trade.isCancelled(),"visitor can interact with villagers");
  org.bukkit.event.player.PlayerInteractEntityEvent armor=new org.bukkit.event.player.PlayerInteractEntityEvent(v,stand);Bukkit.getPluginManager().callEvent(armor);check(armor.isCancelled(),"visitor cannot alter protected armor stands");villager.remove();stand.remove();
  java.util.List<org.bukkit.block.Block> blast=new java.util.ArrayList<>();blast.add(in.getBlock());blast.add(out.getBlock());
  BlockExplodeEvent explode=new BlockExplodeEvent(out.getBlock(),out.getBlock().getState(),blast,0.0f,org.bukkit.ExplosionResult.DESTROY);
  Bukkit.getPluginManager().callEvent(explode);check(!explode.blockList().contains(in.getBlock())&&explode.blockList().contains(out.getBlock()),"explosion protects only spawn blocks");
  org.bukkit.block.Block outside=w.getBlockAt(528,70,0),boundary=w.getBlockAt(527,70,0);
  BlockPistonExtendEvent piston=new BlockPistonExtendEvent(outside,java.util.List.of(boundary),org.bukkit.block.BlockFace.EAST);
  Bukkit.getPluginManager().callEvent(piston);check(piston.isCancelled(),"outside piston cannot move protected block");
  Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"trust GuardBuilder builder");
  Bukkit.getScheduler().runTaskLater(this,()->afterGrant(b,f,v,in,out),80L);
 }catch(Throwable t){fail(t);}}
 private void afterGrant(Player b,Player f,Player v,Location in,Location out){try{
  check(b.hasPermission("fiesta.tag.builder"),"builder permission set via LuckPerms");
  check(!breaking(b,in),"builder allowed inside");
  check(breaking(f,in),"friend blocked before trust");
  Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"lp user GuardBuilder permission set fiesta.spawntag.manage false");
  Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"lp user GuardBuilder permission set fiesta.spawntrust.admin false");
  b.setOp(true);
  Bukkit.getScheduler().runTaskLater(this,()->staffMenuOpen(b,f,v,in),30L);
 }catch(Throwable t){fail(t);}}
 private void staffMenuOpen(Player b,Player f,Player v,Location in){try{
  check(!b.hasPermission("fiesta.spawntag.manage")&&!b.hasPermission("fiesta.spawntrust.admin"),"fixture operator lacks LuckPerms staff nodes");
  checkEmptyTrustMenu(b);
  Bukkit.dispatchCommand(b,"trust");check(b.getOpenInventory().getTopInventory().getHolder().getClass().getName().contains("StaffMenu"),"operator opens staff role menu without LuckPerms staff nodes");
  click(b,headSlot(b,"GuardFriend"));check(b.getOpenInventory().getTopInventory().getItem(11).getType()==Material.LIME_CONCRETE,"staff can choose builder access");click(b,11);
  Bukkit.getScheduler().runTaskLater(this,()->staffBuilderGranted(b,f,v,in),50L);
 }catch(Throwable t){fail(t);}}
 private void staffBuilderGranted(Player b,Player f,Player v,Location in){try{
  check(f.hasPermission("fiesta.tag.builder"),"staff GUI grants builder tag");
  click(b,11);check(b.getOpenInventory().getTopInventory().getItem(11).getType()==Material.RED_CONCRETE,"staff builder removal asks for confirmation");click(b,11);
  Bukkit.getScheduler().runTaskLater(this,()->staffBuilderRemoved(b,f,v,in),50L);
 }catch(Throwable t){fail(t);}}
 private void staffBuilderRemoved(Player b,Player f,Player v,Location in){try{
  check(!f.hasPermission("fiesta.tag.builder"),"staff GUI removes builder tag");click(b,22);
  Bukkit.getScheduler().runTaskLater(this,()->staffHelperTarget(b,f,v,in),5L);
 }catch(Throwable t){fail(t);}}
 private void staffHelperTarget(Player b,Player f,Player v,Location in){try{
  click(b,headSlot(b,"GuardVisitor"));click(b,15);
  Bukkit.getScheduler().runTaskLater(this,()->staffHelperOwner(b,f,v,in),5L);
 }catch(Throwable t){fail(t);}}
 private void staffHelperOwner(Player b,Player f,Player v,Location in){try{
  click(b,headSlot(b,"GuardBuilder"));
  Bukkit.getScheduler().runTaskLater(this,()->staffHelperGranted(b,f,v,in),50L);
 }catch(Throwable t){fail(t);}}
 private void staffHelperGranted(Player b,Player f,Player v,Location in){try{
  check(!breaking(v,in),"staff GUI adds helper to selected builder");
  Bukkit.dispatchCommand(b,"trust remove GuardVisitor player GuardBuilder");
  Bukkit.getScheduler().runTaskLater(this,()->afterStaffGui(b,f,v,in),50L);
 }catch(Throwable t){fail(t);}}
 private void afterStaffGui(Player b,Player f,Player v,Location in){try{
  check(breaking(v,in),"staff can remove helper access");
  Bukkit.dispatchCommand(b,"trust GuardFriend player");
  Bukkit.getScheduler().runTaskLater(this,()->afterTrust(b,f,v,in),80L);
 }catch(Throwable t){fail(t);}}
 private void afterTrust(Player b,Player f,Player v,Location in){try{
  check(!breaking(f,in),"trusted friend allowed");check(breaking(v,in),"untrusted visitor blocked");
  Bukkit.dispatchCommand(f,"trust");check(f.getOpenInventory().getTopInventory().getHolder()==null||!f.getOpenInventory().getTopInventory().getHolder().getClass().getName().contains("TrustMenu"),"trusted friend cannot open management menu");
  Bukkit.dispatchCommand(b,"trust gui");check(b.getOpenInventory().getTopInventory().getHolder().getClass().getName().contains("TrustMenu"),"builder can open trust menu");
  check(b.getOpenInventory().getTopInventory().getItem(0).getType()==Material.PLAYER_HEAD,"trusted player visible in menu");
  InventoryClickEvent select=new InventoryClickEvent(b.getOpenInventory(),InventoryType.SlotType.CONTAINER,0,ClickType.LEFT,InventoryAction.PICKUP_ALL);Bukkit.getPluginManager().callEvent(select);check(select.isCancelled(),"menu items cannot be taken");
  testGrantorLoadRetry(b,f,v,in);
 }catch(Throwable t){fail(t);}}
 private void testGrantorLoadRetry(Player builder,Player helper,Player visitor,Location in)throws Exception{
  org.bukkit.plugin.Plugin guard=Bukkit.getPluginManager().getPlugin("FiestaSpawnGuard");
  java.lang.reflect.Field cache=guard.getClass().getDeclaredField("loadedGrantors");cache.setAccessible(true);((Map<?,?>)cache.get(guard)).remove(builder.getUniqueId());
  luckField=guard.getClass().getDeclaredField("luck");luckField.setAccessible(true);originalLuck=luckField.get(guard);
  Class<?> luckType=Class.forName("net.luckperms.api.LuckPerms"),managerType=Class.forName("net.luckperms.api.model.user.UserManager");
  Object manager=luckType.getMethod("getUserManager").invoke(originalLuck);java.util.concurrent.atomic.AtomicBoolean failOnce=new java.util.concurrent.atomic.AtomicBoolean(true);
  Object wrappedManager=java.lang.reflect.Proxy.newProxyInstance(managerType.getClassLoader(),new Class[]{managerType},(proxy,method,args)->{
   if(method.getName().equals("loadUser")&&args!=null&&args.length==1&&builder.getUniqueId().equals(args[0])&&failOnce.compareAndSet(true,false))return java.util.concurrent.CompletableFuture.failedFuture(new IllegalStateException("fixture transient lookup failure"));
   try{return method.invoke(manager,args);}catch(java.lang.reflect.InvocationTargetException ex){throw ex.getCause();}
  });
  Object wrappedLuck=java.lang.reflect.Proxy.newProxyInstance(luckType.getClassLoader(),new Class[]{luckType},(proxy,method,args)->{
   if(method.getName().equals("getUserManager")&&method.getParameterCount()==0)return wrappedManager;
   try{return method.invoke(originalLuck,args);}catch(java.lang.reflect.InvocationTargetException ex){throw ex.getCause();}
  });luckField.set(guard,wrappedLuck);
  check(breaking(helper,in),"helper access stays denied while the builder permission lookup fails");
  Bukkit.getScheduler().runTaskLater(this,()->{try{
   check(!breaking(helper,in),"helper access recovers after the permission lookup retry");luckField.set(guard,originalLuck);originalLuck=null;luckField=null;
   guiConfirmCancel(builder,helper,visitor,in);
  }catch(Throwable t){fail(t);}},80L);
 }
 private void guiConfirmCancel(Player b,Player f,Player v,Location in){try{
  check(b.getOpenInventory().getTopInventory().getItem(22).getType()==Material.RED_CONCRETE,"removal requires confirmation");
  InventoryClickEvent cancel=new InventoryClickEvent(b.getOpenInventory(),InventoryType.SlotType.CONTAINER,49,ClickType.LEFT,InventoryAction.PICKUP_ALL);Bukkit.getPluginManager().callEvent(cancel);check(!breaking(f,in),"cancel leaves trust intact");
  Bukkit.getScheduler().runTaskLater(this,()->guiAddMenu(b,f,v,in),5L);
 }catch(Throwable t){fail(t);}}
 private void guiAddMenu(Player b,Player f,Player v,Location in){try{
  InventoryClickEvent addMenu=new InventoryClickEvent(b.getOpenInventory(),InventoryType.SlotType.CONTAINER,49,ClickType.LEFT,InventoryAction.PICKUP_ALL);Bukkit.getPluginManager().callEvent(addMenu);
  Bukkit.getScheduler().runTaskLater(this,()->guiAddClick(b,f,v,in),5L);
 }catch(Throwable t){fail(t);}}
 private void guiAddClick(Player b,Player f,Player v,Location in){try{
  click(b,headSlot(b,"GuardVisitor"));
  Bukkit.getScheduler().runTaskLater(this,()->afterGuiAdd(b,f,v,in),50L);
 }catch(Throwable t){fail(t);}}
 private void afterGuiAdd(Player b,Player f,Player v,Location in){try{
  check(!breaking(v,in),"GUI added online helper");
  InventoryClickEvent select=new InventoryClickEvent(b.getOpenInventory(),InventoryType.SlotType.CONTAINER,1,ClickType.LEFT,InventoryAction.PICKUP_ALL);Bukkit.getPluginManager().callEvent(select);
  Bukkit.getScheduler().runTaskLater(this,()->guiRemoveConfirm(b,f,v,in),5L);
 }catch(Throwable t){fail(t);}}
 private void guiRemoveConfirm(Player b,Player f,Player v,Location in){try{
  InventoryClickEvent confirm=new InventoryClickEvent(b.getOpenInventory(),InventoryType.SlotType.CONTAINER,22,ClickType.LEFT,InventoryAction.PICKUP_ALL);Bukkit.getPluginManager().callEvent(confirm);
  Bukkit.getScheduler().runTaskLater(this,()->afterGuiCleanup(b,f,v,in),50L);
 }catch(Throwable t){fail(t);}}
 private void afterGuiCleanup(Player b,Player f,Player v,Location in){try{
  check(breaking(v,in),"GUI confirmation removed helper");
  Bukkit.dispatchCommand(f,"trust GuardVisitor builder");
  Bukkit.dispatchCommand(f,"trust GuardVisitor player");
  Bukkit.getScheduler().runTaskLater(this,()->afterDelegation(b,f,v,in),50L);
 }catch(Throwable t){fail(t);}}
 private void afterDelegation(Player b,Player f,Player v,Location in){try{
  check(breaking(v,in),"trusted friend cannot delegate");check(!v.hasPermission("fiesta.tag.builder"),"trusted friend cannot grant builder tag");
  b.kickPlayer("Fixture: test offline owner");
  Bukkit.getScheduler().runTaskLater(this,()->{try{
   check(!breaking(f,in),"trust remains active with builder offline");
   Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"trust remove GuardFriend player GuardBuilder");
   Bukkit.getScheduler().runTaskLater(this,()->opDefault(f,v,in),60L);
  }catch(Throwable t){fail(t);}},60L);
 }catch(Throwable t){fail(t);}}
 private void opDefault(Player p,Player v,Location in){try{
  check(breaking(p,in),"admin revoked offline builder trust");Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"lp user GuardFriend permission unset fiesta.tag.builder");p.setOp(true);
  Bukkit.getScheduler().runTaskLater(this,()->{try{
   check(p.hasPermission("fiesta.tag.builder")&&!breaking(p,in),"operator receives builder by default");
   Bukkit.dispatchCommand(p,"trust remove GuardFriend builder");
   Bukkit.getScheduler().runTaskLater(this,()->opRevoked(p,v,in),50L);
  }catch(Throwable t){fail(t);}},30L);
 }catch(Throwable t){fail(t);}}
 private void opRevoked(Player p,Player v,Location in){try{
  check(!p.hasPermission("fiesta.tag.builder")&&breaking(p,in),"operator can remove own builder tag");
  Bukkit.dispatchCommand(p,"trust GuardFriend builder");
  Bukkit.getScheduler().runTaskLater(this,()->{try{
   check(p.hasPermission("fiesta.tag.builder")&&!breaking(p,in),"operator can restore own builder tag");
   Bukkit.dispatchCommand(p,"trust gui");click(p,49);
   Bukkit.getScheduler().runTaskLater(this,()->{try{
    click(p,headSlot(p,"GuardFriend"));
    Bukkit.getScheduler().runTaskLater(this,()->selfAdded(p,v,in),40L);
   }catch(Throwable t){fail(t);}},5L);
  }catch(Throwable t){fail(t);}},50L);
 }catch(Throwable t){fail(t);}}
 private void selfAdded(Player p,Player v,Location in){try{
  check(headSlot(p,"GuardFriend")>=0,"operator can add self to GUI as helper");click(p,headSlot(p,"GuardFriend"));
  Bukkit.getScheduler().runTaskLater(this,()->{try{click(p,22);Bukkit.getScheduler().runTaskLater(this,()->{try{
   check(p.getOpenInventory().getTopInventory().getItem(22).getType()==Material.PAPER,"operator can remove self from GUI helper list");
   Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"lp user GuardFriend permission unset fiesta.tag.builder");
   Bukkit.getScheduler().runTaskLater(this,()->{try{
    check(p.hasPermission("fiesta.tag.builder"),"operator default restored without explicit node");Bukkit.dispatchCommand(p,"trust GuardVisitor player");
   Bukkit.getScheduler().runTaskLater(this,()->{try{
    check(!breaking(v,in),"helper trusted by operator builder");p.kickPlayer("Fixture: offline operator");
    Bukkit.getScheduler().runTaskLater(this,()->{try{
     check(!breaking(v,in),"operator helper access persists while owner offline");
     Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"trust remove GuardFriend builder");
     Bukkit.getScheduler().runTaskLater(this,()->{try{check(breaking(v,in),"offline operator revocation removes helper access");corruptTrustFile(v,in);}catch(Throwable t){fail(t);}},50L);
    }catch(Throwable t){fail(t);}},40L);
   }catch(Throwable t){fail(t);}},50L);
   }catch(Throwable t){fail(t);}},40L);
  }catch(Throwable t){fail(t);}},40L);}catch(Throwable t){fail(t);}},5L);
 }catch(Throwable t){fail(t);}}
 private void corruptTrustFile(Player visitor,Location in){try{
  Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"trust GuardFriend builder");
  Bukkit.getScheduler().runTaskLater(this,()->{try{
   Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"trust GuardVisitor player GuardFriend");
   Bukkit.getScheduler().runTaskLater(this,()->{try{
    check(!breaking(visitor,in),"helper access works before trust file corruption");
    org.bukkit.plugin.Plugin guard=Bukkit.getPluginManager().getPlugin("FiestaSpawnGuard");
    java.nio.file.Path trust=guard.getDataFolder().toPath().resolve("trust.yml");String corrupt="not: [valid";
    java.nio.file.Files.writeString(trust,corrupt,java.nio.charset.StandardCharsets.UTF_8);
    java.lang.reflect.Method load=guard.getClass().getDeclaredMethod("loadTrust");load.setAccessible(true);boolean rejected=false;
    try{load.invoke(guard);}catch(java.lang.reflect.InvocationTargetException ex){rejected=true;}
    java.lang.reflect.Field healthy=guard.getClass().getDeclaredField("trustStoreHealthy");healthy.setAccessible(true);
    check(rejected&&!healthy.getBoolean(guard)&&guard.isEnabled(),"bad trust data disables helpers, not spawn protection");
    check(breaking(visitor,in),"corrupt trust data grants no helper access");
    Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"lp user GuardVisitor permission set fiesta.tag.builder true");
    Bukkit.getScheduler().runTaskLater(this,()->{try{
     check(!breaking(visitor,in),"direct builder access remains available with bad trust data");
     Bukkit.dispatchCommand(visitor,"trust");Object holder=visitor.getOpenInventory().getTopInventory().getHolder();
     check(holder==null||!holder.getClass().getName().contains("TrustMenu"),"GUI stays closed while trust data is unreadable");
     check(java.nio.file.Files.readString(trust).equals(corrupt),"corrupt trust data is not overwritten");
     getLogger().info("GUARD_FIXTURE_PASS");Bukkit.shutdown();
    }catch(Throwable t){fail(t);}},40L);
   }catch(Throwable t){fail(t);}},50L);
  }catch(Throwable t){fail(t);}},50L);
 }catch(Throwable t){fail(t);}}
 private void fail(Throwable t){getLogger().severe("GUARD_FIXTURE_FAIL: "+t);t.printStackTrace();Bukkit.getScheduler().runTask(this,Bukkit::shutdown);}
}
